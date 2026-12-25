package com.trevorism.gcloud.service

import com.google.cloud.tasks.v2beta3.HttpRequest

import groovy.transform.TypeChecked
import java.time.Instant

@TypeChecked
interface TaskQueue {

    void create(String taskId, Instant runTime, HttpRequest request)
    void delete(String taskId)

}
