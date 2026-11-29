package com.trevorism.gcloud.service.type

import com.trevorism.gcloud.schedule.model.ScheduledTask
import org.junit.jupiter.api.Test

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * @author tbrooks
 */
class HourlyScheduleTypeTest {

    private static final ZonedDateTime NOW = ZonedDateTime.of(2026,11,27,23,5,0,0,ZoneId.of("UTC"))

    @Test
    void testGetName() {
        def type = new HourlyScheduleType()
        assert type.name == "hourly"
    }

    @Test
    void testSecondsLaterCase(){
        long millis = countdownMillis(NOW, NOW.plusSeconds(30))
        assert millis == 30000
    }

    @Test
    void testPastCase(){
        def millis = countdownMillis(NOW, NOW.minusMinutes(30))
        assert millis == 1800000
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
    void testFarApartSameDay(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2022,5,9,6,30,30,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2022,5,9,18,55,30,0,ZoneId.of("UTC"))
        long countdownTime = countdownMillis(now, desiredTime)
        assert countdownTime == 2100000
    }

    @Test
    void testEveryRunUntilTheHorizonIsReturned(){
        ZonedDateTime desiredTime = ZonedDateTime.of(2026,11,20,4,30,11,0,ZoneId.of("UTC"))
        ZonedDateTime now = ZonedDateTime.of(2026,11,27,9,30,10,0,ZoneId.of("UTC"))
        ScheduledTask task = new ScheduledTask(startDate: Date.from(desiredTime.toInstant()))
        def runTimes = new HourlyScheduleType().runTimesUntil(task, now.toInstant(), now.plusMinutes(65).toInstant())
        assert runTimes == [now.plusSeconds(1).toInstant(), now.plusHours(1).plusSeconds(1).toInstant()]
    }

    private static long countdownMillis(ZonedDateTime now, ZonedDateTime desiredTime) {
        ScheduledTask task = new ScheduledTask(startDate: Date.from(desiredTime.toInstant()))
        Duration.between(now.toInstant(), new HourlyScheduleType().nextRunTime(task, now.toInstant())).toMillis()
    }
}
