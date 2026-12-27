package com.onyx.darie.calin.gentleglowonyxboox.schedule;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import com.google.gson.Gson;
import com.onyx.darie.calin.gentleglowonyxboox.light.Light;
import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfiguration;
import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfigurationEditor;
import com.onyx.darie.calin.gentleglowonyxboox.setup.GentleGlowApplication;
import com.onyx.darie.calin.gentleglowonyxboox.shortcut.LocationPreset;
import com.onyx.darie.calin.gentleglowonyxboox.storage.Storage;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.Disposable;

import static android.content.Context.POWER_SERVICE;

public class LightScheduler {
    public static final String ScheduleEntryIntentKey = "scheduleEntry";

    public Schedule defaultScheduleFromSunsetTime(LocalTime sunsetTime) {
        LocalTime midnight = LocalTime.parse("00:30");
        LocalTime nightStartTime = sunsetTime.minusMinutes(50);
        LocalTime sunriseTime = midnight.plusMinutes(sunsetTime.until(midnight, ChronoUnit.MINUTES));
        LocalTime dawnStartTime = sunriseTime.minusMinutes(50);

        ArrayList<ScheduleEntry> entries = new ArrayList<>();
        entries.add(
                new ScheduleEntry(
                        nightStartTime,
                        ScheduledLightState.onWithConfiguration("Night", 0)
                )
        );
        entries.add(
                new ScheduleEntry(
                        dawnStartTime,
                        ScheduledLightState.onWithConfiguration("Dawn", 2)
                )
        );
        entries.add(
                new ScheduleEntry(
                        sunriseTime.plusHours(1),
                        ScheduledLightState.off()
                )
        );
        return new Schedule(entries, false);
    }

    /** Starting point until the times are edited on the Schedule screen. */
    private Schedule dayEveningNight() {
        ArrayList<ScheduleEntry> entries = new ArrayList<>();
        entries.add(new ScheduleEntry(LocalTime.of(7, 0), ScheduledLightState.onWithConfiguration("Day", 2)));
        entries.add(new ScheduleEntry(LocalTime.of(18, 0), ScheduledLightState.onWithConfiguration("Sunset", 3)));
        entries.add(new ScheduleEntry(LocalTime.of(21, 0), ScheduledLightState.onWithConfiguration("Night", 0)));
        return new Schedule(entries, false);
    }

    public void turnOn() {
        Schedule oldSchedule = getSchedule();
        Schedule newSchedule = new Schedule(oldSchedule.entries, true);
        storage.save(newSchedule);

        if (!oldSchedule.isOn) {
            restoreAllAlarms(newSchedule);
        }
        restoreScheduledLight(newSchedule);
    }

    private void scheduleAlarmRefresh() {
        scheduleAlarmRefresh(0, "00:30");
        scheduleAlarmRefresh(1, "12:00");
    }

    private void scheduleAlarmRefresh(int id, String time) {
        Intent intent = new Intent(context, AlarmRefresher.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarmManager.setWindow(
                AlarmManager.RTC,
                getNextOccurrenceOfTime(LocalTime.parse(time), ZonedDateTime.now())
                        .toEpochSecond() * 1000,
                worstCaseAndroidAlarmDelayMinutes * 60 * 1000,
                pendingIntent);
    }

    public void turnOff() {
        Schedule schedule = getSchedule();
        storage.save(new Schedule(schedule.entries, false));

        for (ScheduleEntry entry : schedule.entries) {
            removeAlarm(entry);
        }
    }

    private void restoreScheduledLight(Schedule schedule) {
        if (!schedule.isOn) return;
        if (schedule.entries.isEmpty()) return;

        if (new LocationPreset(context).isInside()) return;

        apply(entryFor(LocalTime.now()));
    }

    /** The entry in force at a time of day, whether or not the schedule is switched on. */
    public ScheduleEntry entryFor(LocalTime time) {
        Schedule schedule = getSchedule();
        if (schedule.entries.isEmpty()) return null;
        return schedule.entries.stream()
                .filter(e -> e.timeOfDay.compareTo(time) <= 0)
                .max(scheduleEntryComparatorByTime)
                .orElse(schedule.entries.get(schedule.entries.size() - 1));
    }

    public boolean add(ScheduleEntry scheduleEntry) {
        Schedule schedule = getSchedule();
        Optional<ScheduleEntry> entryOptional = schedule.entries.stream().filter(existingEntry -> existingEntry.timeOfDay.equals(scheduleEntry.timeOfDay)).findFirst();
        if (entryOptional.isPresent())
            return false;
        addAlarm(scheduleEntry, ZonedDateTime.now(ZoneId.systemDefault()));
        addToStorage(scheduleEntry);
        return true;
    }

    public void remove(LocalTime time) {
        Schedule schedule = getSchedule();
        Optional<ScheduleEntry> entryOptional = schedule.entries.stream().filter(scheduleEntry -> scheduleEntry.timeOfDay.equals(time)).findFirst();
        if (entryOptional.isPresent()) {
            removeAlarm(entryOptional.get());
            removeFromStorage(schedule, entryOptional.get());
        }
    }

    public void replace(LocalTime oldTimeOfDay, ScheduleEntry editedEntry) {
        remove(oldTimeOfDay);
        add(editedEntry);
    }

    private void addToStorage(ScheduleEntry scheduleEntry) {
        Schedule schedule = getSchedule();
        schedule.entries.add(scheduleEntry);
        schedule.entries.sort(Comparator.comparing(entry -> entry.timeOfDay));
        storage.save(schedule);
    }

    public Schedule getSchedule() {
        Schedule defaultSchedule = dayEveningNight();
        return atTodaysSunTimes(storage.loadOrDefault(defaultSchedule).value);
    }

    /** Moves sunrise/sunset entries to today's clock times in the tablet's time zone. */
    private Schedule atTodaysSunTimes(Schedule schedule) {
        SunLocation place = SunLocation.load(context);
        if (place == null) return schedule;
        ArrayList<ScheduleEntry> entries = new ArrayList<>();
        for (ScheduleEntry entry : schedule.entries) {
            LocalTime sunTime = entry.sun == null ? null : SunTimes.of("sunrise".equals(entry.sun),
                    LocalDate.now(), place.latitude, place.longitude, ZoneId.systemDefault());
            entries.add(sunTime == null ? entry : entry.at(sunTime.plusMinutes(entry.offsetMinutes)));
        }
        entries.sort(Comparator.comparing(entry -> entry.timeOfDay));
        return new Schedule(entries, schedule.isOn);
    }

    /** Replaces the schedule with sunrise = Day, before sunset = Sunset, after sunset = Night. */
    public void useSunTimes() {
        Schedule old = getSchedule();
        for (ScheduleEntry entry : old.entries) {
            removeAlarm(entry);
        }
        ArrayList<ScheduleEntry> entries = new ArrayList<>();
        entries.add(new ScheduleEntry(LocalTime.of(7, 0), ScheduledLightState.onWithConfiguration("Day", 2), "sunrise", 0));
        entries.add(new ScheduleEntry(LocalTime.of(18, 0), ScheduledLightState.onWithConfiguration("Sunset", 3), "sunset", -30));
        entries.add(new ScheduleEntry(LocalTime.of(21, 0), ScheduledLightState.onWithConfiguration("Night", 0), "sunset", 90));
        storage.save(new Schedule(entries, old.isOn));
        if (old.isOn) restoreAllAlarms();
    }

    /**
     * Moves an entry to an exact time (sun == null) or to an offset from sunrise or sunset.
     * Returns false, changing nothing, if another entry is already at the resulting time.
     */
    public boolean retime(ScheduleEntry changed, LocalTime exactTime, String sun, int offsetMinutes) {
        Schedule schedule = getSchedule();
        LocalTime time = exactTime;
        if (sun != null) {
            SunLocation place = SunLocation.load(context);
            if (place == null) return false;
            LocalTime sunTime = SunTimes.of("sunrise".equals(sun), LocalDate.now(),
                    place.latitude, place.longitude, ZoneId.systemDefault());
            if (sunTime == null) return false;
            time = sunTime.plusMinutes(offsetMinutes);
        }
        int position = -1;
        for (int i = 0; i < schedule.entries.size(); i++) {
            LocalTime other = schedule.entries.get(i).timeOfDay;
            if (other.equals(changed.timeOfDay)) position = i;
            else if (other.equals(time)) return false;
        }
        if (position < 0) return false;
        ScheduleEntry old = schedule.entries.get(position);
        removeAlarm(old);
        schedule.entries.set(position, new ScheduleEntry(time, old.scheduledLightState, sun, offsetMinutes));
        schedule.entries.sort(Comparator.comparing(entry -> entry.timeOfDay));
        storage.save(schedule);
        if (schedule.isOn) {
            restoreAllAlarms();
            restoreScheduledLight(getSchedule());
        }
        return true;
    }

    private void removeFromStorage(Schedule schedule, ScheduleEntry entry) {
        schedule.entries.remove(entry);
        storage.save(schedule);
    }

    private void removeAlarm(ScheduleEntry entry) {
        PendingIntent pendingIntent = getPendingIntent(entry);
        alarmManager.cancel(pendingIntent);
    }

    private void addAlarm(ScheduleEntry scheduleEntry, ZonedDateTime referenceTime) {
        addMainAlarm(scheduleEntry, referenceTime);
        addRedundantAlarm(scheduleEntry, referenceTime);
    }

    private void addMainAlarm(ScheduleEntry scheduleEntry, ZonedDateTime referenceTime) {
        PendingIntent pendingIntent = getPendingIntent(scheduleEntry);

        ZonedDateTime nextOccurrenceOfTime = getNextOccurrenceOfTime(
                    scheduleEntry.timeOfDay,
                referenceTime)
                .minusMinutes(worstCaseAndroidAlarmDelayMinutes);
        alarmManager.setWindow(
                AlarmManager.RTC,
                nextOccurrenceOfTime.toEpochSecond() * 1000,
                worstCaseAndroidAlarmDelayMinutes * 60 * 1000,
                pendingIntent);
    }
    private void addRedundantAlarm(ScheduleEntry scheduleEntry, ZonedDateTime referenceTime) {
        PendingIntent pendingIntent = getPendingIntent(scheduleEntry);

        ZonedDateTime nextOccurrenceOfTime = getNextOccurrenceOfTime(
                    scheduleEntry.timeOfDay,
                referenceTime);
        alarmManager.set(
                AlarmManager.RTC,
                nextOccurrenceOfTime.toEpochSecond() * 1000,
                pendingIntent);
    }

    private ZonedDateTime getNextOccurrenceOfTime(LocalTime timeOfDay, ZonedDateTime referenceTime) {
        ZonedDateTime desiredTimeForToday = referenceTime
                .withHour(timeOfDay.getHour())
                .withMinute(timeOfDay.getMinute())
                .withSecond(0)
                .withNano(0);
        ZonedDateTime nextOccurrenceOfTime = desiredTimeForToday.isBefore(referenceTime) ?
                desiredTimeForToday.plusDays(1)
                : desiredTimeForToday;
        return nextOccurrenceOfTime;
    }

    public boolean isOn() {
        Schedule schedule = getSchedule();
        return schedule.isOn;
    }

    Comparator<ScheduleEntry> scheduleEntryComparatorByTime = (s1, s2) ->
            (int) ((s1.timeOfDay.toNanoOfDay() - s2.timeOfDay.toNanoOfDay()) / 1000000000);

    public void handleAlarm(LocalTime timeOfDay) {
        Schedule schedule = getSchedule();
        if (!schedule.isOn) return;
        if (schedule.entries.isEmpty()) return;

        if (!LocalTime.now().isBefore(timeOfDay) && timeOfDay.until(LocalTime.now(), ChronoUnit.HOURS) < 22) {
            restoreScheduledLight(schedule);

            return;
        }

        final long secondsUntilSwitch = LocalTime.now().isBefore(timeOfDay) ?
                LocalTime.now().until(timeOfDay, ChronoUnit.SECONDS) :
                (long) 24 * 3600 + LocalTime.now().until(timeOfDay, ChronoUnit.SECONDS);

        if (secondsUntilSwitch > (worstCaseAndroidAlarmDelayMinutes + 1) * 60)
            return;

        Handler handler = new Handler(Looper.getMainLooper());
        Runnable restore = () -> {
            restoreScheduledLight(getSchedule());
        };
        handler.postDelayed(restore, (secondsUntilSwitch + 1) * 1000);
    }

    private void apply(ScheduleEntry scheduleEntry) {
        if (!scheduleEntry.scheduledLightState.isOn) {
            light.turnOff();
            return;
        }

        Disposable lightSubscription = light.getBrightnessAndWarmthState$().subscribe();
        Disposable lightIsOnSubscription = light.isOn$().subscribe();
        light.turnOn();
        AtomicReference<Disposable> subscriptionRef = new AtomicReference<>();
        subscriptionRef.set(configurationEditor.getLightConfigurationChoices$().subscribeOn(AndroidSchedulers.mainThread())
                .subscribe(choice -> {
                    if (choice.getSelectedIndex() == scheduleEntry.scheduledLightState.LightConfigurationIndexFallback) {
                        subscriptionRef.get().dispose();
                        lightSubscription.dispose();
                        lightIsOnSubscription.dispose();
                    } else {
                        Handler handler = new Handler(Looper.getMainLooper());
                        handler.post(() -> {

                            LightConfiguration[] choices = configurationEditor.getLightConfigurationChoice().getChoices();
                            int index = IntStream.range(0, choices.length)
                                    .filter(i -> scheduleEntry.scheduledLightState.lightConfigurationNameMain.equals(choices[i].name))
                                    .findFirst().orElse(scheduleEntry.scheduledLightState.LightConfigurationIndexFallback);

                            configurationEditor.getChooseCurrentLightConfigurationRequest$()
                                    .onNext(index);
                        });
                    }
                }));
    }

    private PendingIntent getPendingIntent(ScheduleEntry scheduleEntry) {
        return getPendingIntent(intent -> {
            intent.putExtra(ScheduleEntryIntentKey, json.toJson(scheduleEntry));
        }, alarmId(scheduleEntry));
    }

    private int alarmId(ScheduleEntry entry) {
        if (entry.sun == null) return entry.timeOfDay.toSecondOfDay();
        return ("sunrise".equals(entry.sun) ? 100_000 : 200_000) + entry.offsetMinutes;
    }

    protected PendingIntent getPendingIntent(Consumer<Intent> intentConfig, int id) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intentConfig.accept(intent);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return pendingIntent;
    }

    public LightScheduler(
            Context context,
            Storage<Schedule> storage,
            LightConfigurationEditor configurationEditor,
            Light light
    ) {
        this.context = context;
        this.storage = storage;
        this.configurationEditor = configurationEditor;
        alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        this.light = light;
    }

    private final int worstCaseAndroidAlarmDelayMinutes = 10;

    private final Gson json = new Gson();
    private final Context context;
    private final Storage<Schedule> storage;
    private final LightConfigurationEditor configurationEditor;
    private final AlarmManager alarmManager;

    private final Light light;

    public static class AlarmReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            PowerManager pm = (PowerManager) context.getSystemService(POWER_SERVICE);

            if (pm.isInteractive()) {
                String alarmEntryAsJson = intent.getStringExtra(ScheduleEntryIntentKey);
                Gson json = new Gson();
                ScheduleEntry alarmEntry = json.fromJson(alarmEntryAsJson, ScheduleEntry.class);

                LightScheduler scheduler = ((GentleGlowApplication) context.getApplicationContext()).getScheduleDependencies().getLightScheduler();
                scheduler.handleAlarm(alarmEntry.timeOfDay);
            } else {

                IntentFilter filter = new IntentFilter();
                filter.addAction(Intent.ACTION_SCREEN_ON);

                context.getApplicationContext().registerReceiver(new RestoreReceiver(), filter);
            }
        }
    }

    public static class AlarmRefresher extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            LightScheduler scheduler = ((GentleGlowApplication) context.getApplicationContext()).getScheduleDependencies().getLightScheduler();
            SunLocation.refresh(context);
            scheduler.restoreAllAlarms();
        }
    }

    public static class RestoreReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            LightScheduler scheduler = ((GentleGlowApplication) context.getApplicationContext()).getScheduleDependencies().getLightScheduler();
            scheduler.restore();
        }
    }

    private void restore() {
        Schedule schedule = getSchedule();
        restoreAllAlarms(schedule);
        restoreScheduledLight(schedule);
    }

    public void restoreAllAlarms() {
        Schedule schedule = getSchedule();
        restoreAllAlarms(schedule);
    }

    private void restoreAllAlarms(Schedule schedule) {
        for (ScheduleEntry entry : schedule.entries) {
            addAlarm(entry, ZonedDateTime.now(ZoneId.systemDefault()));
        }
        scheduleAlarmRefresh();
    }

    public class Schedule {
        public final ArrayList<ScheduleEntry> entries;
        public final boolean isOn;

        public Schedule(ArrayList<ScheduleEntry> entries, boolean isOn) {
            this.entries = entries;
            this.isOn = isOn;
        }
    }
}