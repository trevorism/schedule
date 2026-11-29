package com.trevorism.gcloud.service

import com.google.cloud.tasks.v2beta3.HttpRequest
import com.trevorism.PropertiesProvider
import com.trevorism.data.exception.DataOperationException
import com.trevorism.gcloud.schedule.model.ScheduledTask
import com.trevorism.gcloud.webapi.controller.TestScheduleService
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/**
 * @author tbrooks
 */
class DefaultScheduleServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-27T23:05:00Z")
    private static final Instant DAILY_RUN_LATER_THIS_HOUR = Instant.parse("2026-11-27T23:35:00Z")

    DefaultScheduleService scheduleService
    private int addedToQueue = 0
    private TestSecureHttpClient datastore
    private List<String> createdTaskIds = []
    private List<String> deletedTaskIds = []

    @BeforeEach
    void setup() {
        datastore = new TestSecureHttpClient()
        scheduleService = new DefaultScheduleService()
        scheduleService.singletonClient = datastore
        scheduleService.secureHttpClient = datastore
        scheduleService.internalTokenHttpClient = new TestSecureHttpClient()
        scheduleService.propertiesProvider = [getProperty: { String propertyName -> return propertyName }] as PropertiesProvider
        scheduleService.taskQueue = [
                create: { String taskId, Instant runTime, HttpRequest request -> createdTaskIds << taskId },
                delete: { String taskId -> deletedTaskIds << taskId }
        ] as TaskQueue

        addedToQueue = 0
        scheduleService.create(TestScheduleService.createTestScheduledTaskNow(), null)
    }

    @Test
    void testCreate() {
        ScheduledTask task = new ScheduledTask(id: "456", name: "test2", type: "immediate", startDate: new Date(), enabled: false, endpoint: "endpoint", httpMethod: "get")
        ScheduledTask createdTask = scheduleService.create(task, null)
        assert scheduleService.list().size() == 2
        assert createdTask.id
    }

    @Test
    void testGet() {
        ScheduledTask task = scheduleService.get("123")
        assert task.name == "test"
        assert task.id == "123"
        assert !task.enabled
    }

    @Test
    void testGetPropagatesDatastoreFailuresOtherThanNotFound() {
        scheduleService.secureHttpClient = TestSecureHttpClient.respondingWith(500)
        Assertions.assertThrows(DataOperationException, () -> scheduleService.get("123"))
    }

    @Test
    void testList() {
        assert scheduleService.list()
        assert scheduleService.list().size() == 1
    }

    @Test
    void testDelete() {
        assert scheduleService.delete("123", null)
    }

    @Test
    void testUpdate() {
        ScheduledTask task = new ScheduledTask(id: "123", name: "test", type: "hourly", startDate: new Date(), enabled: false, endpoint: "endpoint", requestJson: "{}")
        scheduleService.update("123", task)
        assert scheduleService.list().size() == 1
        assert !scheduleService.get("123").enabled
        assert scheduleService.get("123").type == "hourly"
    }


    @Test
    void testCleanup() {
        assert !scheduleService.cleanup()
    }

    @Test
    void testShouldBeEnqueuedDaily() {
        ScheduledTask task1 = createTestTask("daily", Date.from(NOW.minus(4, ChronoUnit.DAYS).minusSeconds(30 * 60)))
        assert !shouldBeEnqueued(task1)

        ScheduledTask task2 = createTestTask("daily", Date.from(NOW.minus(4, ChronoUnit.DAYS).plusSeconds(30 * 60)))
        assert shouldBeEnqueued(task2)

        ScheduledTask task3 = createTestTask("daily", Date.from(NOW.minusSeconds(30 * 60)))
        assert !shouldBeEnqueued(task3)

        ScheduledTask task4 = createTestTask("daily", Date.from(NOW.plusSeconds(30 * 60)))
        assert shouldBeEnqueued(task4)

        ScheduledTask task5 = createTestTask("daily", Date.from(NOW.plus(1, ChronoUnit.DAYS).plusSeconds(30 * 60)))
        assert !shouldBeEnqueued(task5)

        ScheduledTask task6 = createTestTask("daily", Date.from(NOW.plusSeconds(90 * 60)))
        assert !shouldBeEnqueued(task6)
    }

    @Test
    void testShouldBeEnqueuedHourly() {
        ScheduledTask task1 = createTestTask("hourly", Date.from(NOW.minus(4, ChronoUnit.DAYS).minusSeconds(30 * 60)))
        assert shouldBeEnqueued(task1)

        ScheduledTask task2 = createTestTask("hourly", Date.from(NOW.minus(4, ChronoUnit.DAYS).plusSeconds(30 * 60)))
        assert shouldBeEnqueued(task2)

        ScheduledTask task3 = createTestTask("hourly", Date.from(NOW.minusSeconds(30 * 60)))
        assert shouldBeEnqueued(task3)

        ScheduledTask task4 = createTestTask("hourly", Date.from(NOW.plusSeconds(30 * 60)))
        assert shouldBeEnqueued(task4)

        ScheduledTask task5 = createTestTask("hourly", Date.from(NOW.plus(1, ChronoUnit.DAYS).plusSeconds(30 * 60)))
        assert !shouldBeEnqueued(task5)

        ScheduledTask task6 = createTestTask("hourly", Date.from(NOW.plusSeconds(90 * 60)))
        assert !shouldBeEnqueued(task6)
    }

    @Test
    void testShouldBeEnqueuedImmediate() {
        ScheduledTask task1 = createTestTask(null, Date.from(NOW.minus(4, ChronoUnit.DAYS).minusSeconds(30 * 60)))
        assert shouldBeEnqueued(task1)

        ScheduledTask task2 = createTestTask(null, Date.from(NOW.minus(4, ChronoUnit.DAYS).plusSeconds(30 * 60)))
        assert shouldBeEnqueued(task2)

        ScheduledTask task3 = createTestTask("blah", Date.from(NOW.minusSeconds(30 * 60)))
        assert shouldBeEnqueued(task3)

        ScheduledTask task4 = createTestTask("immediate", Date.from(NOW.plusSeconds(30 * 60)))
        assert shouldBeEnqueued(task4)

        ScheduledTask task5 = createTestTask(null, Date.from(NOW.plus(1, ChronoUnit.DAYS).plusSeconds(30 * 60)))
        assert !shouldBeEnqueued(task5)

        ScheduledTask task6 = createTestTask("immed", Date.from(NOW.plusSeconds(90 * 60)))
        assert !shouldBeEnqueued(task6)
    }

    @Test
    void testDisabledTaskIsNeverEnqueued() {
        ScheduledTask task = createTestTask("hourly", Date.from(NOW.minusSeconds(60)))
        task.enabled = false
        assert !shouldBeEnqueued(task)
    }

    @Test
    void testEnqueueHorizonCoversSchedulerDrift() {
        assert shouldBeEnqueued(createTestTask("daily", Date.from(NOW.minus(3, ChronoUnit.DAYS).plus(Duration.ofMinutes(62)))))
        assert !shouldBeEnqueued(createTestTask("daily", Date.from(NOW.minus(3, ChronoUnit.DAYS).plus(Duration.ofMinutes(65)).plusSeconds(1))))
    }

    @Test
    void testTaskIdIdentifiesTheScheduleRunAndRequest() {
        String taskId = DefaultScheduleService.taskId(dailyTask(), DAILY_RUN_LATER_THIS_HOUR)
        assert taskId ==~ /789-${DAILY_RUN_LATER_THIS_HOUR.toEpochMilli()}-[0-9a-f]+/
        assert taskId == DefaultScheduleService.taskId(dailyTask(), DAILY_RUN_LATER_THIS_HOUR)
        assert taskId != DefaultScheduleService.taskId(dailyTask(), DAILY_RUN_LATER_THIS_HOUR.plus(1, ChronoUnit.DAYS))

        ScheduledTask changedRequest = dailyTask()
        changedRequest.requestJson = '{"changed":true}'
        assert taskId != DefaultScheduleService.taskId(changedRequest, DAILY_RUN_LATER_THIS_HOUR)
    }

    @Test
    void testTaskIdOnlyContainsCharactersCloudTasksAllows() {
        ScheduledTask task = dailyTask()
        task.id = "a/b c"
        assert DefaultScheduleService.taskId(task, NOW) ==~ /[A-Za-z0-9_-]+/
    }

    @Test
    void testEnqueueAllContinuesPastAScheduleThatFailsToEnqueue() {
        ScheduledTask failingSchedule = dailyTask()
        ScheduledTask healthySchedule = dailyTask()
        healthySchedule.id = "790"
        datastore.tasks = [failingSchedule, healthySchedule]
        scheduleService.taskQueue = [
                create: { String taskId, Instant runTime, HttpRequest request ->
                    if (taskId.startsWith("789-")) {
                        throw new IllegalStateException("Cloud Tasks rejected the task")
                    }
                    createdTaskIds << taskId
                },
                delete: { String taskId -> deletedTaskIds << taskId }
        ] as TaskQueue
        scheduleService.clock = Clock.fixed(Instant.parse("2026-11-27T23:30:11Z"), ZoneOffset.UTC)

        scheduleService.enqueueAll()

        assert createdTaskIds.size() == 1
        assert createdTaskIds[0].startsWith("790-")
    }

    @Test
    void testCreateAndTheNextEnqueueAllUseTheSameTaskIds() {
        datastore.tasks.clear()
        scheduleService.clock = Clock.fixed(Instant.parse("2026-11-27T23:15:00Z"), ZoneOffset.UTC)
        scheduleService.create(dailyTask(), null)

        scheduleService.clock = Clock.fixed(Instant.parse("2026-11-27T23:30:11Z"), ZoneOffset.UTC)
        scheduleService.enqueueAll()

        assert createdTaskIds.size() == 2
        assert createdTaskIds[0] == createdTaskIds[1]
    }

    @Test
    void testUpdateThatChangesTheRequestCancelsTheQueuedRun() {
        createDailyTaskAtNow()
        String originalTaskId = createdTaskIds[0]

        ScheduledTask changedEndpoint = dailyTask()
        changedEndpoint.endpoint = "https://changed.trevorism.com/api"
        scheduleService.update("789", changedEndpoint)

        assert deletedTaskIds == [originalTaskId]
        assert createdTaskIds.size() == 2
        assert createdTaskIds[1] != originalTaskId
    }

    @Test
    void testUpdateThatKeepsTheRequestLeavesTheQueuedRun() {
        createDailyTaskAtNow()

        ScheduledTask renamed = dailyTask()
        renamed.name = "renamed"
        scheduleService.update("789", renamed)

        assert !deletedTaskIds
        assert createdTaskIds.size() == 2
        assert createdTaskIds[0] == createdTaskIds[1]
    }

    @Test
    void testUpdateThatDisablesTheTaskCancelsTheQueuedRun() {
        createDailyTaskAtNow()

        ScheduledTask disabled = dailyTask()
        disabled.enabled = false
        scheduleService.update("789", disabled)

        assert deletedTaskIds == [createdTaskIds[0]]
        assert createdTaskIds.size() == 1
    }

    @Test
    void testDeleteCancelsTheQueuedRun() {
        createDailyTaskAtNow()

        scheduleService.delete("789", null)

        assert deletedTaskIds == [createdTaskIds[0]]
    }

    private void createDailyTaskAtNow() {
        datastore.tasks.clear()
        scheduleService.clock = Clock.fixed(NOW, ZoneOffset.UTC)
        scheduleService.create(dailyTask(), null)
        assert createdTaskIds.size() == 1
    }

    private static boolean shouldBeEnqueued(ScheduledTask task) {
        !DefaultScheduleService.runTimesToEnqueue(task, NOW).isEmpty()
    }

    private static ScheduledTask dailyTask() {
        new ScheduledTask(id: "789", name: "test", type: "daily", startDate: Date.from(DAILY_RUN_LATER_THIS_HOUR.minus(4, ChronoUnit.DAYS)),
                enabled: true, endpoint: "https://endpoint.trevorism.com/api", httpMethod: "post", requestJson: "{}")
    }

    private ScheduledTask createTestTask(String daily, Date startDate) {
        ScheduledTask task = new ScheduledTask(name: "test", type: daily, startDate: startDate, enabled: true, endpoint: "endpoint", requestJson: "{}")
        task
    }

}
