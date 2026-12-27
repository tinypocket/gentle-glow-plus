package com.onyx.darie.calin.gentleglowonyxboox.schedule;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

/** Sunrise and sunset from the standard sunrise equation; good to a couple of minutes, works offline. */
public class SunTimes {
    private SunTimes() {}

    /** Local clock time in the zone, or null when the sun does not cross the horizon that day. */
    public static LocalTime of(boolean sunrise, LocalDate date, double latitude, double longitude, ZoneId zone) {
        // days since 2000-01-01 12:00 UTC, at local solar noon
        double day = ChronoUnit.DAYS.between(LocalDate.of(2000, 1, 1), date) - longitude / 360.0;
        double anomaly = Math.toRadians((357.5291 + 0.98560028 * day) % 360);
        double center = 1.9148 * Math.sin(anomaly) + 0.0200 * Math.sin(2 * anomaly) + 0.0003 * Math.sin(3 * anomaly);
        double ecliptic = Math.toRadians((Math.toDegrees(anomaly) + center + 180 + 102.9372) % 360);
        double transit = 2451545.0 + day + 0.0053 * Math.sin(anomaly) - 0.0069 * Math.sin(2 * ecliptic);
        double declination = Math.asin(Math.sin(ecliptic) * Math.sin(Math.toRadians(23.4397)));
        double phi = Math.toRadians(latitude);
        double cosHourAngle = (Math.sin(Math.toRadians(-0.833)) - Math.sin(phi) * Math.sin(declination))
                / (Math.cos(phi) * Math.cos(declination));
        if (cosHourAngle < -1 || cosHourAngle > 1) return null;
        double hourAngle = Math.toDegrees(Math.acos(cosHourAngle)) / 360.0;
        double julian = sunrise ? transit - hourAngle : transit + hourAngle;
        long epochSecond = Math.round((julian - 2440587.5) * 86400);
        return Instant.ofEpochSecond(epochSecond).atZone(zone == null ? ZoneOffset.UTC : zone)
                .toLocalTime().truncatedTo(ChronoUnit.MINUTES);
    }
}
