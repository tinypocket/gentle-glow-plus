package com.onyx.darie.calin.gentleglowonyxboox.autocolor;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import com.onyx.android.sdk.api.device.brightness.BaseBrightnessProvider;
import com.onyx.android.sdk.api.device.brightness.BrightnessController;
import com.onyx.android.sdk.api.device.brightness.BrightnessType;
import com.onyx.android.sdk.device.BaseDevice;
import com.onyx.darie.calin.gentleglowonyxboox.light.BrightnessAndWarmth;
import com.onyx.darie.calin.gentleglowonyxboox.light.Warmth;
import com.onyx.darie.calin.gentleglowonyxboox.onyx.Frontlight;
import com.onyx.darie.calin.gentleglowonyxboox.onyx.setup.OnyxSetup;
import com.onyx.darie.calin.gentleglowonyxboox.schedule.SunLocation;
import com.onyx.darie.calin.gentleglowonyxboox.schedule.SunTimes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * While on, the color temperature follows the sun. Presets, the schedule and shortcuts then
 * set only the brightness.
 */
public class AutoColor {
    private static final long STEP = 10 * 60 * 1000;

    private AutoColor() {}

    public static boolean isSupported(Context context) {
        return BrightnessController.getBrightnessType(context) == BrightnessType.CTM;
    }

    public static boolean isOn(Context context) {
        return context.getSharedPreferences("autocolor", Context.MODE_PRIVATE).getBoolean("on", false);
    }

    public static void setOn(Context context, boolean on) {
        context.getSharedPreferences("autocolor", Context.MODE_PRIVATE).edit().putBoolean("on", on).apply();
        update(context);
    }

    /** The warmth used in daytime, in percent. */
    public static int dayWarmth(Context context) {
        return context.getSharedPreferences("autocolor", Context.MODE_PRIVATE)
                .getInt("day", ColorCurve.DEFAULT_DAY);
    }

    /** The warmth used at night, in percent. */
    public static int nightWarmth(Context context) {
        return context.getSharedPreferences("autocolor", Context.MODE_PRIVATE)
                .getInt("night", ColorCurve.DEFAULT_NIGHT);
    }

    public static void setRange(Context context, int day, int night) {
        context.getSharedPreferences("autocolor", Context.MODE_PRIVATE).edit()
                .putInt("day", day).putInt("night", night).apply();
        update(context);
    }

    /** Without a location, sunrise is taken as 07:00 and sunset as 18:00. */
    public static int warmthNow(Context context) {
        LocalTime sunrise = null;
        LocalTime sunset = null;
        SunLocation place = SunLocation.load(context);
        if (place != null) {
            sunrise = SunTimes.of(true, LocalDate.now(), place.latitude, place.longitude, ZoneId.systemDefault());
            sunset = SunTimes.of(false, LocalDate.now(), place.latitude, place.longitude, ZoneId.systemDefault());
        }
        return ColorCurve.warmth(LocalTime.now(),
                sunrise != null ? sunrise : LocalTime.of(7, 0),
                sunset != null ? sunset : LocalTime.of(18, 0),
                dayWarmth(context), nightWarmth(context));
    }

    /** What to actually send to the light when asked for this. */
    public static BrightnessAndWarmth adjust(Context context, BrightnessAndWarmth asked) {
        return isOn(context)
                ? new BrightnessAndWarmth(asked.brightness, new Warmth(warmthNow(context)))
                : asked;
    }

    /** Sets the color for the current time, and keeps coming back while auto color is on. */
    public static void update(Context context) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent next = PendingIntent.getBroadcast(context, 0, new Intent(context, Tick.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (!isOn(context) || !isSupported(context)) {
            alarms.cancel(next);
            return;
        }
        alarms.setWindow(AlarmManager.RTC, System.currentTimeMillis() + STEP, STEP, next);
        SunLocation.refresh(context);
        if (!Frontlight.hasPermissions()) return;
        BaseBrightnessProvider brightness =
                BrightnessController.getBrightnessProvider(context, BaseDevice.LIGHT_TYPE_CTM_BRIGHTNESS);
        if (!brightness.isLightOn()) return;
        BaseBrightnessProvider temperature =
                BrightnessController.getBrightnessProvider(context, BaseDevice.LIGHT_TYPE_CTM_TEMPERATURE);
        int wanted = OnyxSetup.getOutputRange(context, BaseDevice.LIGHT_TYPE_CTM_TEMPERATURE).getUpper()
                * warmthNow(context) / 100;
        if (temperature.getValue() != wanted) temperature.setValue(wanted);
    }

    /** Catches up as soon as the screen comes on. */
    public static void watchScreen(Context context) {
        context.registerReceiver(new Tick(), new IntentFilter(Intent.ACTION_SCREEN_ON));
    }

    public static class Tick extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            update(context.getApplicationContext());
        }
    }
}
