package com.trevorism.gcloud.service.type

import com.trevorism.gcloud.schedule.model.ScheduledTask
import org.junit.jupiter.api.Test

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * @author tbrooks
 */
class ImmediateScheduleTypeTest {

    private static final ZonedDateTime NOW = ZonedDateTime.of(2026,11,27,23,5,0,0,ZoneId.of("UTC"))

    @Test
    void testGetName() {
        def type = new ImmediateScheduleType()
        assert type.name == "immediate"
    }

    @Test
    void testGetCountdownMillis() {
        assert countdownMillis(NOW, NOW) == 0
    }

    @Test
    void testSecondsLaterCase(){
        long millis = countdownMillis(NOW, NOW.plusSeconds(30))
        assert millis == 30000
    }

    @Test
    void testPastCase(){
        assert countdownMillis(NOW, NOW.minusMinutes(30)) == 0
    }

    @Test
    void testExactlyOneHour(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,10,12,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,10,11,30,30,0,ZoneId.of("UTC"))

        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 3600000
    }

    @Test
    void testEdgeCaseOverADayBreak(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,10,0,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,23,50,30,0,ZoneId.of("UTC"))

        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2400000
    }

    @Test
    void testEdgeCaseOverAYearBreak(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,1,1,0,20,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2021,12,31,23,30,30,0,ZoneId.of("UTC"))

        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 3000000
    }

    @Test
    void testStartDateBeyondTheHorizonIsNotYetDue(){
        ScheduledTask task = new ScheduledTask(startDate: Date.from(NOW.plusHours(3).toInstant()))
        assert !new ImmediateScheduleType().runTimesUntil(task, NOW.toInstant(), NOW.plusHours(1).toInstant())
    }

    private static long countdownMillis(ZonedDateTime now, ZonedDateTime desiredTime) {
        ScheduledTask task = new ScheduledTask(startDate: Date.from(desiredTime.toInstant()))
        Instant runTime = new ImmediateScheduleType().runTimesUntil(task, now.toInstant(), now.plusDays(1).toInstant()).first()
        Math.max(0L, Duration.between(now.toInstant(), runTime).toMillis())
    }
}
