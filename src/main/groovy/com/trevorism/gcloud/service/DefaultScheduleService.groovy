package com.trevorism.gcloud.service

import com.google.cloud.tasks.v2beta3.HttpMethod
import com.google.cloud.tasks.v2beta3.HttpRequest
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.protobuf.ByteString
import com.trevorism.PropertiesProvider
import com.trevorism.data.FastDatastoreRepository
import com.trevorism.data.Repository
import com.trevorism.data.exception.DataOperationException
import com.trevorism.gcloud.schedule.model.DatastoreTokenRequest
import com.trevorism.gcloud.schedule.model.InternalTokenRequest
import com.trevorism.gcloud.schedule.model.ScheduledTask
import com.trevorism.gcloud.service.type.ScheduleType
import com.trevorism.gcloud.service.type.ScheduleTypeFactory
import com.trevorism.http.HttpClient
import com.trevorism.http.JsonHttpClient
import com.trevorism.http.util.InvalidRequestException
import com.trevorism.https.SecureHttpClient
import com.trevorism.https.SecureHttpClientBase
import com.trevorism.https.token.ObtainTokenFromAuthServiceFromPropertiesFile
import com.trevorism.https.token.ObtainTokenFromParameter
import io.micronaut.http.HttpStatus
import io.micronaut.http.exceptions.HttpStatusException
import jakarta.inject.Inject
import org.slf4j.Logger
import org.slf4j.LoggerFactory

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.util.zip.CRC32

@jakarta.inject.Singleton
class DefaultScheduleService implements ScheduleService {

    private static final Logger log = LoggerFactory.getLogger(DefaultScheduleService)

    private static final Duration ENQUEUE_HORIZON = Duration.ofMinutes(65)

    private Gson gson = new GsonBuilder().disableHtmlEscaping().setDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").create()
    private HttpClient singletonClient = new JsonHttpClient()
    private SecureHttpClient internalTokenHttpClient
    private Clock clock = Clock.systemUTC()

    @Inject
    private SecureHttpClient secureHttpClient
    @Inject
    PropertiesProvider propertiesProvider
    @Inject
    private TaskQueue taskQueue

    @Override
    ScheduledTask create(ScheduledTask schedule, String tenantId) {
        schedule = ScheduledTaskValidator.cleanup(schedule, tenantId)
        ScheduledTaskValidator.validate(schedule)
        Repository<ScheduledTask> repository = new FastDatastoreRepository<>(ScheduledTask, secureHttpClient)
        schedule = repository.create(schedule)
        enqueue(schedule, repository)
        return schedule
    }

    @Override
    ScheduledTask get(String id) {
        Repository<ScheduledTask> repository = new FastDatastoreRepository<>(ScheduledTask, secureHttpClient)
        findById(repository, id)
    }

    @Override
    ScheduledTask update(String id, ScheduledTask schedule) {
        schedule = ScheduledTaskValidator.cleanup(schedule, null)
        ScheduledTaskValidator.validate(schedule)

        ScheduledTask existingTask = get(id)
        schedule.id = existingTask.id
        schedule.tenantId = existingTask.tenantId
        Repository<ScheduledTask> repository = new FastDatastoreRepository<>(ScheduledTask, secureHttpClient)
        schedule = repository.update(existingTask.id, schedule)

        cancelSupersededRuns(existingTask, schedule)
        enqueue(schedule, repository)
        return schedule
    }

    @Override
    List<ScheduledTask> list() {
        Repository<ScheduledTask> repository = new FastDatastoreRepository<>(ScheduledTask, secureHttpClient)
        repository.list()
    }

    @Override
    ScheduledTask delete(String id, String tenantId) {
        String scheduleToken = getInternalToken(tenantId)
        SecureHttpClient internalSecureHttpClient = new SecureHttpClientBase(singletonClient, new ObtainTokenFromParameter(scheduleToken)) {}
        Repository<ScheduledTask> repository = new FastDatastoreRepository<>(ScheduledTask, internalSecureHttpClient)
        ScheduledTask task = findById(repository, id)
        if (task) {
            repository.delete(task.id)
            cancelSupersededRuns(task, null)
        }
        return task
    }

    private void cancelSupersededRuns(ScheduledTask previous, ScheduledTask current) {
        Instant now = Instant.now(clock)
        List<String> supersededTaskIds = queuedTaskIds(previous, now) - queuedTaskIds(current, now)
        supersededTaskIds.each { String taskId -> taskQueue.delete(taskId) }
    }

    private static List<String> queuedTaskIds(ScheduledTask schedule, Instant now) {
        if (!schedule) {
            return []
        }
        runTimesToEnqueue(schedule, now).collect { Instant runTime -> taskId(schedule, runTime) }
    }

    private static ScheduledTask findById(Repository<ScheduledTask> repository, String id) {
        try {
            return repository.get(id)
        } catch (DataOperationException e) {
            if (isNotFound(e)) {
                throw new HttpStatusException(HttpStatus.NOT_FOUND, "Scheduled task ${id} not found")
            }
            throw e
        }
    }

    private static boolean isNotFound(DataOperationException e) {
        Throwable cause = e.cause
        cause instanceof InvalidRequestException && cause.statusCode == HttpStatus.NOT_FOUND.code
    }

    @Override
    void enqueue(ScheduledTask schedule, Repository<ScheduledTask> repository) {
        enqueueWithToken(schedule, repository, null)
    }

    private void enqueueWithToken(ScheduledTask schedule, Repository<ScheduledTask> repository, String internalToken) {
        List<Instant> runTimes = runTimesToEnqueue(schedule, Instant.now(clock))
        if (runTimes) {
            String token = internalToken ?: getInternalToken(schedule.tenantId)
            enqueueSchedule(schedule, runTimes, repository, token)
        }
    }

    @Override
    boolean enqueueAll() {
        List<ScheduledTask> list = getScheduledTasksAcrossAllTenants()
        Map<String, String> internalTokensByTenant = [:]
        list.each { ScheduledTask schedule ->
            try {
                if (!internalTokensByTenant.containsKey(schedule.tenantId)) {
                    internalTokensByTenant.put(schedule.tenantId, getInternalToken(schedule.tenantId))
                }
                String token = internalTokensByTenant.get(schedule.tenantId)
                SecureHttpClient httpInternalClient = new SecureHttpClientBase(singletonClient, new ObtainTokenFromParameter(token)) {}
                Repository<ScheduledTask> repository = new FastDatastoreRepository<>(ScheduledTask, httpInternalClient)
                enqueueWithToken(schedule, repository, token)
            } catch (Exception enqueueFailure) {
                log.error("Unable to enqueue schedule ${schedule.id} (${schedule.name}); continuing with the remaining schedules", enqueueFailure)
            }
        }
        return list
    }

    @Override
    boolean cleanup() {
        List<ScheduledTask> list = getScheduledTasksAcrossAllTenants()
        def date = Date.from(ZonedDateTime.now().minusDays(1).toInstant())
        def immediates = list.findAll { it.type == "immediate" && it.startDate < date }
        log.info("Number of old schedules to delete: ${immediates.size()}")
        immediates.each {
            delete(it.id, it.tenantId)
        }
        return immediates
    }

    private void enqueueSchedule(ScheduledTask schedule, List<Instant> runTimes, Repository<ScheduledTask> repository, String internalToken) {
        HttpRequest httpRequest = constructHttpRequest(schedule, internalToken)
        runTimes.each { Instant runTime ->
            log.info("Enqueuing schedule ${schedule.name} to run at ${runTime}")
            taskQueue.create(taskId(schedule, runTime), runTime, httpRequest)
        }

        if (ScheduleTypeFactory.create(schedule.type).name == ScheduleTypeFactory.IMMEDIATE) {
            schedule.enabled = false
            log.debug("Updating schedule.enabled to false since the schedule is already enqueued. This avoids accidental multiple invocations.")
            repository.update(schedule.id, schedule)
        }
    }

    private static String taskId(ScheduledTask schedule, Instant runTime) {
        CRC32 requestChecksum = new CRC32()
        requestChecksum.update([schedule.endpoint, schedule.httpMethod, schedule.requestJson].join("\n").getBytes(StandardCharsets.UTF_8))
        "${schedule.id}-${runTime.toEpochMilli()}-${Long.toHexString(requestChecksum.value)}".replaceAll(/[^A-Za-z0-9_-]/, "_")
    }

    private HttpRequest constructHttpRequest(ScheduledTask schedule, String scheduleToken) {
        HttpRequest.Builder httpBuilder = HttpRequest.newBuilder().setUrl(schedule.endpoint).putHeaders("Content-Type", "application/json")
        if (scheduleToken) {
            httpBuilder = httpBuilder.putHeaders(SecureHttpClient.AUTHORIZATION, SecureHttpClient.BEARER_ + scheduleToken)
        }
        if (schedule.httpMethod == "get") {
            httpBuilder = httpBuilder.setHttpMethod(HttpMethod.GET)
        } else if (schedule.httpMethod == "post") {
            httpBuilder = httpBuilder.setBody(ByteString.copyFrom(schedule.requestJson, Charset.defaultCharset())).setHttpMethod(HttpMethod.POST)
        } else if (schedule.httpMethod == "put") {
            httpBuilder = httpBuilder.setBody(ByteString.copyFrom(schedule.requestJson, Charset.defaultCharset())).setHttpMethod(HttpMethod.PUT)
        } else if (schedule.httpMethod == "patch") {
            httpBuilder = httpBuilder.setBody(ByteString.copyFrom(schedule.requestJson, Charset.defaultCharset())).setHttpMethod(HttpMethod.PATCH)
        } else if (schedule.httpMethod == "delete") {
            httpBuilder = httpBuilder.setHttpMethod(HttpMethod.DELETE)
        }
        httpBuilder.build()
    }

    private static List<Instant> runTimesToEnqueue(ScheduledTask schedule, Instant now) {
        if (!schedule.enabled) {
            return []
        }
        ScheduleType type = ScheduleTypeFactory.create(schedule.type)
        type.runTimesUntil(schedule, now, now.plus(ENQUEUE_HORIZON))
    }

    private String getInternalToken(String tenantId) {
        try {
            String subject = propertiesProvider.getProperty("clientId")
            InternalTokenRequest tokenRequest = new InternalTokenRequest(subject: subject, tenantId: tenantId)
            return getInternalTokenHttpClient().post("https://auth.trevorism.com/token/internal", new Gson().toJson(tokenRequest))
        } catch (Exception ignored) {
            log.warn("Unable to get token; new schedules will not be authenticated.")
        }
        return null
    }

    private SecureHttpClient getInternalTokenHttpClient() {
        if (internalTokenHttpClient == null) {
            internalTokenHttpClient = new SecureHttpClientBase(singletonClient, new ObtainTokenFromAuthServiceFromPropertiesFile()) {}
        }
        return internalTokenHttpClient
    }

    private List<ScheduledTask> getScheduledTasksAcrossAllTenants() {
        String token = getTokenForSystemRoleToDatastoreAudience()
        SecureHttpClient httpClientForSystemRoleToDatastoreAudience = new SecureHttpClientBase(singletonClient,
                new ObtainTokenFromParameter(token)) {}
        Repository<ScheduledTask> repository = new FastDatastoreRepository<>(ScheduledTask, httpClientForSystemRoleToDatastoreAudience)
        return repository.all()
    }

    private String getTokenForSystemRoleToDatastoreAudience() {
        try {
            DatastoreTokenRequest tokenRequest = DatastoreTokenRequest.get(propertiesProvider)
            return secureHttpClient.post("https://auth.trevorism.com/token", gson.toJson(tokenRequest))
        } catch (Exception e) {
            log.error("Unable to get token", e)
            throw e
        }
    }
}
