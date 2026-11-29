package com.trevorism.gcloud.service.type

import com.trevorism.gcloud.schedule.model.ScheduledTask
import org.junit.jupiter.api.Test

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * @author tbrooks
 */
class DailyScheduleTypeTest {

    private static final ZonedDateTime NOW = ZonedDateTime.of(2026,11,27,23,5,0,0,ZoneId.of("UTC"))

    @Test
    void testGetName() {
        def type = new DailyScheduleType()
        assert type.name == "daily"
    }

    @Test
    void testGetCountdownMillis() {
        assert 0L == countdownMillis(NOW, NOW)
        assert Duration.ofHours(23).plusMinutes(30).toMillis() == countdownMillis(NOW, NOW.minusMinutes(30))
        assert Duration.ofSeconds(30).toMillis() == countdownMillis(NOW, NOW.plusSeconds(30))
    }

    @Test
    void testSecondsLaterCase(){
        long millis = countdownMillis(NOW, NOW.minusDays(7).plusSeconds(30))
        assert millis == 30000
    }

    @Test
    void testNoStartDateNeverRuns(){
        assert !new DailyScheduleType().runTimesUntil(new ScheduledTask(), NOW.toInstant(), NOW.plusDays(7).toInstant())
    }

    @Test
    void testEdgeCaseOverADayBreak(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,10,0,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,23,50,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2400000
    }

    @Test
    void testEdgeCaseOverADayBreakFromPreviousDay(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,5,0,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,23,50,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2400000
    }

    @Test
    void testFarApartSameDay(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,9,6,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,18,55,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == Duration.ofHours(11).plusMinutes(35).toMillis()
    }

    @Test
    void testFarApartSameDayInFuture(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,9,18,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,6,55,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == Duration.ofHours(11).plusMinutes(35).toMillis()
    }

    @Test
    void testEdgeCaseOverAYearBreak(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,1,1,0,20,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2021,12,31,23,30,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 3000000
    }

    @Test
    void testEdgeCaseOverAYearBreakFromPreviousYear(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2021,1,1,0,20,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2021,12,31,23,30,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 3000000
    }

    @Test
    void testLaterInTheElevenPmHourRunsToday(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2026,11,23,23,35,0,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(NOW, desiredTime)
        assert countdownTime == Duration.ofMinutes(30).toMillis()
    }

    private static long countdownMillis(ZonedDateTime now, ZonedDateTime desiredTime) {
        ScheduledTask task = new ScheduledTask(startDate: Date.from(desiredTime.toInstant()))
        Duration.between(now.toInstant(), new DailyScheduleType().nextRunTime(task, now.toInstant())).toMillis()
    }

}
