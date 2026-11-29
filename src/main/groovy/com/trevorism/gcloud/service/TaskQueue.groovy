package com.trevorism.gcloud.service

import com.google.cloud.tasks.v2beta3.HttpRequest

import java.time.Instant

interface TaskQueue {

    void create(String taskId, Instant runTime, HttpRequest request)
    void delete(String taskId)

}
