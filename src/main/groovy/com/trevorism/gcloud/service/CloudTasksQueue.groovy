package com.trevorism.gcloud.service

import com.google.api.gax.rpc.AlreadyExistsException
import com.google.api.gax.rpc.ApiException
import com.google.api.gax.rpc.NotFoundException
import com.google.cloud.tasks.v2beta3.CloudTasksClient
import com.google.cloud.tasks.v2beta3.HttpRequest
import com.google.cloud.tasks.v2beta3.QueueName
import com.google.cloud.tasks.v2beta3.Task
import com.google.cloud.tasks.v2beta3.TaskName
import com.google.protobuf.Timestamp
import groovy.transform.TypeChecked
import jakarta.inject.Singleton
import org.slf4j.Logger
import org.slf4j.LoggerFactory

import java.time.Instant
import java.util.concurrent.TimeUnit

@TypeChecked
@Singleton
class CloudTasksQueue implements TaskQueue {

    private static final Logger log = LoggerFactory.getLogger(CloudTasksQueue)

    private static final String PROJECT = "trevorism-action"
    private static final String LOCATION = "us-east4"
    private static final String QUEUE = "default"

    @Override
    void create(String taskId, Instant runTime, HttpRequest request) {
        Task task = Task.newBuilder()
                .setName(TaskName.of(PROJECT, LOCATION, QUEUE, taskId).toString())
                .setScheduleTime(Timestamp.newBuilder().setSeconds(runTime.epochSecond).setNanos(runTime.nano).build())
                .setHttpRequest(request)
                .build()
        withClient { CloudTasksClient client ->
            try {
                client.createTask(QueueName.of(PROJECT, LOCATION, QUEUE), task)
            } catch (AlreadyExistsException ignored) {
                log.info("Task ${taskId} is already enqueued")
            }
        }
    }

    @Override
    void delete(String taskId) {
        withClient { CloudTasksClient client ->
            try {
                client.deleteTask(TaskName.of(PROJECT, LOCATION, QUEUE, taskId))
                log.info("Cancelled superseded task ${taskId}")
            } catch (NotFoundException ignored) {
                log.debug("Task ${taskId} is no longer queued")
            } catch (ApiException cancellationFailure) {
                log.warn("Unable to cancel superseded task ${taskId}", cancellationFailure)
            }
        }
    }

    private static void withClient(Closure action) {
        CloudTasksClient client = CloudTasksClient.create()
        try {
            action(client)
        } finally {
            client.shutdown()
            client.awaitTermination(3, TimeUnit.SECONDS)
        }
    }
}
