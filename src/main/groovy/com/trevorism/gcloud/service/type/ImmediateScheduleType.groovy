package com.trevorism.gcloud.service.type

import com.trevorism.gcloud.schedule.model.ScheduledTask

import java.time.Instant

/**
 * @author tbrooks
 * Immediate runs if at the start date,
 * or immediately if the start date has already occurred
 */
class ImmediateScheduleType implements ScheduleType{

    @Override
    String getName() {
        ScheduleTypeFactory.IMMEDIATE
    }

    @Override
    List<Instant> runTimesUntil(ScheduledTask schedule, Instant now, Instant until) {
        Instant start = schedule.startDate?.toInstant()
        start && !start.isAfter(until) ? [start] : []
    }
}
