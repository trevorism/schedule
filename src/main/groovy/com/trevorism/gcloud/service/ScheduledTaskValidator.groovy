package com.trevorism.gcloud.service

import com.trevorism.gcloud.schedule.model.ScheduledTask
import com.trevorism.gcloud.service.type.ScheduleTypeFactory
import com.trevorism.http.util.CleanUrl
import io.micronaut.http.HttpStatus
import io.micronaut.http.exceptions.HttpStatusException

/**
 * @author tbrooks
 */
class ScheduledTaskValidator {

    private static final List<String> SUPPORTED_TYPES = [ScheduleTypeFactory.IMMEDIATE, ScheduleTypeFactory.HOURLY, ScheduleTypeFactory.DAILY, ScheduleTypeFactory.WEEKLY]

    static ScheduledTask cleanup(ScheduledTask task, String tenantId){
        task.tenantId = tenantId
        task.name = task.name?.toLowerCase()
        task.httpMethod = task.httpMethod?.toLowerCase()
        task.type = task.type?.toLowerCase() ?: ScheduleTypeFactory.IMMEDIATE
        if(task.endpoint)
            task.endpoint = CleanUrl.startWithHttps(task.endpoint)

        return task
    }

    static void validate(ScheduledTask scheduledTask) {
        try{
            (!scheduledTask.id) ?: Long.parseLong(scheduledTask.id)
            if(!scheduledTask.name)
                throw new RuntimeException("Scheduled task must have a name")
            if(!(["get","post","put","delete","patch"].contains(scheduledTask.httpMethod)))
                throw new RuntimeException("Invalid http method")
            if(!scheduledTask.endpoint)
                throw new RuntimeException("Endpoint not specified")
            if(!(SUPPORTED_TYPES.contains(scheduledTask.type)))
                throw new RuntimeException("Invalid schedule type")
            if(!scheduledTask.startDate)
                throw new RuntimeException("Start date not specified")

        }catch (Exception e){
            throw new HttpStatusException(HttpStatus.BAD_REQUEST, "Error creating schedule: ${e.message}")
        }
    }
}
