package com.trevorism.gcloud.service.type

import com.trevorism.gcloud.schedule.model.ScheduledTask

import java.time.Duration
import java.time.Instant

abstract class RecurringScheduleType implements ScheduleType {

    abstract Duration getPeriod()

    Instant nextRunTime(ScheduledTask schedule, Instant now) {
        if (!schedule.startDate) {
            return null
        }
        Instant start = schedule.startDate.toInstant()
        if (!now.isAfter(start)) {
            return start
        }
        long completedPeriods = Duration.between(start, now).dividedBy(period)
        Instant latestRun = start.plus(period.multipliedBy(completedPeriods))
        return latestRun.isBefore(now) ? latestRun.plus(period) : latestRun
    }

    @Override
    List<Instant> runTimesUntil(ScheduledTask schedule, Instant now, Instant until) {
        List<Instant> runTimes = []
        for (Instant runTime = nextRunTime(schedule, now); runTime && !runTime.isAfter(until); runTime = runTime.plus(period)) {
            runTimes << runTime
        }
        return runTimes
    }
}
