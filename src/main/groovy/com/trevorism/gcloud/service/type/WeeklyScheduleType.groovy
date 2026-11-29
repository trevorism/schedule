package com.trevorism.gcloud.service.type

import java.time.Duration

class WeeklyScheduleType extends RecurringScheduleType {

    @Override
    String getName() {
        ScheduleTypeFactory.WEEKLY
    }

    @Override
    Duration getPeriod() {
        Duration.ofDays(7)
    }
}
