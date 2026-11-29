package com.trevorism.gcloud.service.type

import java.time.Duration

/**
 * @author tbrooks
 */
class DailyScheduleType extends RecurringScheduleType {
    @Override
    String getName() {
        ScheduleTypeFactory.DAILY
    }

    @Override
    Duration getPeriod() {
        Duration.ofDays(1)
    }
}
