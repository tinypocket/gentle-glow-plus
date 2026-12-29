package com.onyx.darie.calin.gentleglowonyxboox.autocolor;

import java.time.LocalTime;

/** Warmth in percent for a time of day: cool by day, warmer from late afternoon, warmest at night. */
public class ColorCurve {
    public static final int DEFAULT_DAY = 10;
    public static final int DEFAULT_NIGHT = 90;

    private ColorCurve() {}

    public static int warmth(LocalTime now, LocalTime sunrise, LocalTime sunset, int day, int night) {
        double morning = 1 - ease(minutesSince(sunrise, now), -30, 90);
        double evening = ease(minutesSince(sunset, now), -150, 60);
        return (int) Math.round(day + (night - day) * Math.max(morning, evening));
    }

    private static double minutesSince(LocalTime then, LocalTime now) {
        return (now.toSecondOfDay() - then.toSecondOfDay()) / 60.0;
    }

    /** 0 before from, 1 after to, with a soft start and end. */
    private static double ease(double at, double from, double to) {
        double x = Math.min(1, Math.max(0, (at - from) / (to - from)));
        return x * x * (3 - 2 * x);
    }
}
