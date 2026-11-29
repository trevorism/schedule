package com.trevorism.gcloud.service.type

import com.trevorism.gcloud.schedule.model.ScheduledTask

import java.time.Instant

/**
 * @author tbrooks
 */
interface ScheduleType {

    String getName()
    List<Instant> runTimesUntil(ScheduledTask schedule, Instant now, Instant until)

}
