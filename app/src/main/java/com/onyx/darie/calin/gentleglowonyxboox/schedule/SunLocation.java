package com.onyx.darie.calin.gentleglowonyxboox.schedule;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.android.gms.location.LocationServices;

/** Where sunrise and sunset are calculated for. Stays on the device. */
public class SunLocation {
    public final double latitude;
    public final double longitude;

    private SunLocation(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public static SunLocation load(Context context) {
        SharedPreferences preferences = context.getSharedPreferences("sun", Context.MODE_PRIVATE);
        if (preferences == null || !preferences.contains("latitude")) return null;
        return new SunLocation(preferences.getFloat("latitude", 0), preferences.getFloat("longitude", 0));
    }

    public static void save(Context context, double latitude, double longitude, boolean followTablet) {
        context.getSharedPreferences("sun", Context.MODE_PRIVATE).edit()
                .putFloat("latitude", (float) latitude)
                .putFloat("longitude", (float) longitude)
                .putBoolean("follow", followTablet)
                .apply();
    }

    /** Follows the tablet when location is allowed and on; otherwise the saved place stays. */
    public static void refresh(Context context) {
        if (load(context) == null
                || !context.getSharedPreferences("sun", Context.MODE_PRIVATE).getBoolean("follow", false)) return;
        try {
            LocationServices.getFusedLocationProviderClient(context).getLastLocation()
                    .addOnSuccessListener(here -> {
                        if (here != null) save(context, here.getLatitude(), here.getLongitude(), true);
                    });
        } catch (SecurityException ignore) {
            // no permission: keep the saved place
        }
    }
}
