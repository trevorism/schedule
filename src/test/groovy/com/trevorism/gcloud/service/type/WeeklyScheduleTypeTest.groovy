package com.trevorism.gcloud.service.type

import com.trevorism.gcloud.schedule.model.ScheduledTask
import org.junit.jupiter.api.Test

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

class WeeklyScheduleTypeTest {

    private static final ZonedDateTime NOW = ZonedDateTime.of(2026,11,27,23,5,0,0,ZoneId.of("UTC"))

    @Test
    void testGetName() {
        def type = new WeeklyScheduleType()
        assert type.name == "weekly"
    }

    @Test
    void testGetCountdownMillis() {
        assert Duration.ofDays(7).minusMinutes(30).toMillis() == countdownMillis(NOW, NOW.minusMinutes(30))
        assert 0L == countdownMillis(NOW, NOW)
        assert countdownMillis(NOW, NOW.plusSeconds(30)) > 0
        assert countdownMillis(NOW, NOW.plusSeconds(30)) < 1000 * 60 * 60

    }

    @Test
    void testSecondsLaterCase(){
        long millis = countdownMillis(NOW, NOW.minusWeeks(3).plusSeconds(30))
        assert millis == 30000
    }

    @Test
    void testEdgeCaseOverADayBreak(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,10,0,30,30,0, ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,23,50,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2400000
    }

    @Test
    void testEdgeCaseOverADayBreak2(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,9,0,30,30,0, ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,8,23,50,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2400000
    }

    @Test
    void testEdgeCaseOverADayBreak3(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,8,0,30,30,0, ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,7,23,50,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2400000
    }

    @Test
    void testFarApartSameDay(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,9,6,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,18,55,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == Duration.ofDays(7).minusHours(12).minusMinutes(25).toMillis()
    }

    @Test
    void testFarApartSameDayInFuture(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,9,18,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,6,55,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == Duration.ofHours(11).plusMinutes(35).toMillis()
    }

    @Test
    void testEdgeCaseOverADayBreakFromPreviousWeek(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,8,0,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,14,23,50,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2400000
    }

    @Test
    void testEdgeCaseOverAYearBreak(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,12,24,0,20,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2021,12,31,23,30,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == Duration.between(now, desiredTime).toMillis()
    }

    @Test
    void testEdgeCaseOverAYearBreakFromPreviousYear(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2021,1,2,0,20,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2021,12,31,23,30,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 3000000
    }

    @Test
    void testMondayJustAfterMidnightDoesNotRunOnWednesday(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2026,11,23,0,10,0,0,ZoneId.of("UTC"))
        ZonedDateTime tuesdayNight = ZonedDateTime.of(2026,11,24,23,30,0,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(tuesdayNight, desiredTime)
        assert countdownTime == Duration.ofDays(5).plusMinutes(40).toMillis()
    }

    private static long countdownMillis(ZonedDateTime now, ZonedDateTime desiredTime) {
        ScheduledTask task = new ScheduledTask(startDate: Date.from(desiredTime.toInstant()))
        Duration.between(now.toInstant(), new WeeklyScheduleType().nextRunTime(task, now.toInstant())).toMillis()
    }
}
