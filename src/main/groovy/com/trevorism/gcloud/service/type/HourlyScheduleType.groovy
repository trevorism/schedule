package com.trevorism.gcloud.service.type

import java.time.Duration

/**
 * @author tbrooks
 */
class HourlyScheduleType extends RecurringScheduleType {

    @Override
    String getName() {
        ScheduleTypeFactory.HOURLY
    }

    @Override
    Duration getPeriod() {
        Duration.ofHours(1)
    }
}
