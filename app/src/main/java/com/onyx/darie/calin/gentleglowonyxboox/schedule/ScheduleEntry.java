package com.onyx.darie.calin.gentleglowonyxboox.schedule;

import java.time.LocalTime;

public class ScheduleEntry {
    public final LocalTime timeOfDay;
    public final ScheduledLightState scheduledLightState;
    /** "sunrise" or "sunset" when the time moves with the sun; null for a fixed clock time. */
    public final String sun;
    public final int offsetMinutes;

    public ScheduleEntry(LocalTime timeOfDay, ScheduledLightState scheduledLightState) {
        this(timeOfDay, scheduledLightState, null, 0);
    }

    public ScheduleEntry(LocalTime timeOfDay, ScheduledLightState scheduledLightState, String sun, int offsetMinutes) {
        this.timeOfDay = timeOfDay;
        this.scheduledLightState = scheduledLightState;
        this.sun = sun;
        this.offsetMinutes = offsetMinutes;
    }

    public ScheduleEntry withState(ScheduledLightState state) {
        return new ScheduleEntry(timeOfDay, state, sun, offsetMinutes);
    }

    public ScheduleEntry at(LocalTime time) {
        return new ScheduleEntry(time, scheduledLightState, sun, offsetMinutes);
    }

    public String label() {
        if (sun == null) return timeOfDay.toString();
        String offset = offsetMinutes == 0 ? "" : String.format(" %+d min", offsetMinutes);
        return timeOfDay + " (" + sun + offset + ")";
    }


    @Override
    public String toString() {
        return "ScheduleEntry{" +
                "timeOfDay=" + timeOfDay +
                ", scheduledLightState=" + scheduledLightState +
                '}';
    }
}
