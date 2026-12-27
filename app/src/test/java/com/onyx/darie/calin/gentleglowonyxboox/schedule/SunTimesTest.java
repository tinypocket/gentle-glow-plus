package com.onyx.darie.calin.gentleglowonyxboox.schedule;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.junit.Assert.assertTrue;

public class SunTimesTest {
    private final ZoneId seattle = ZoneId.of("America/Los_Angeles");

    private void assertNear(String expected, boolean sunrise, String date) {
        LocalTime actual = SunTimes.of(sunrise, LocalDate.parse(date), 47.61, -122.33, seattle);
        long minutes = Math.abs(java.time.Duration.between(LocalTime.parse(expected), actual).toMinutes());
        assertTrue(date + " expected " + expected + " got " + actual, minutes <= 3);
    }

    @Test
    public void winterAndSummerInSeattleFollowDaylightSaving() {
        assertNear("07:55", true, "2026-12-21");
        assertNear("16:20", false, "2026-12-21");
        assertNear("05:12", true, "2026-06-21");
        assertNear("21:11", false, "2026-06-21");
    }
}
