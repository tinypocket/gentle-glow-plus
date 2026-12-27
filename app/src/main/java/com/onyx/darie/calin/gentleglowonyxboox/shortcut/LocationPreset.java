package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.util.Log;

import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationServices;

import java.util.Collections;

/** One place (church, say) where a chosen preset takes over, restoring the previous one on leaving. */
public class LocationPreset {
    public static final float RADIUS_METERS = 200;
    private static final String TAG = "LocationPreset";

    private final Context context;
    private final SharedPreferences preferences;

    public LocationPreset(Context context) {
        this.context = context.getApplicationContext() == null ? context : context.getApplicationContext();
        this.preferences = this.context.getSharedPreferences("locationPreset", Context.MODE_PRIVATE);
    }

    public boolean isEnabled() {
        return preferences != null && preferences.getBoolean("enabled", false);
    }

    public boolean isInside() {
        return isEnabled() && preferences.getBoolean("inside", false);
    }

    public int presetIndex() {
        return preferences.getInt("preset", -1);
    }

    /** "lat, lon" of the saved place, or empty. */
    public String coordinates() {
        return preferences.getString("coordinates", "");
    }

    public boolean hasPermissions() {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public void enable(double latitude, double longitude, int presetIndex) {
        preferences.edit()
                .putBoolean("enabled", true)
                .putBoolean("inside", false)
                .putInt("preset", presetIndex)
                .putString("coordinates", latitude + ", " + longitude)
                .apply();
        register();
    }

    public void disable() {
        LocationServices.getGeofencingClient(context).removeGeofences(pendingIntent());
        preferences.edit().putBoolean("enabled", false).putBoolean("inside", false).apply();
    }

    /** Geofences are dropped on reboot and reinstall, so this is called again then. */
    public void register() {
        if (!isEnabled() || !hasPermissions()) return;
        String[] parts = coordinates().split(",");
        Geofence fence = new Geofence.Builder()
                .setRequestId("place")
                .setCircularRegion(Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()), RADIUS_METERS)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER | Geofence.GEOFENCE_TRANSITION_EXIT)
                .build();
        GeofencingRequest request = new GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofences(Collections.singletonList(fence))
                .build();
        try {
            LocationServices.getGeofencingClient(context).addGeofences(request, pendingIntent())
                    .addOnSuccessListener(ignore -> Log.i(TAG, "watching the place"))
                    .addOnFailureListener(error -> Log.w(TAG, "could not watch the place", error));
        } catch (SecurityException error) {
            Log.w(TAG, "location permission missing", error);
        }
    }

    public void enter() {
        if (!isEnabled() || preferences.getBoolean("inside", false)) return;
        PresetApplier applier = new PresetApplier(context);
        if (!applier.isReady()) return;
        preferences.edit()
                .putBoolean("inside", true)
                .putInt("previousPreset", applier.saved().getSelectedIndex())
                .putBoolean("previousOn", applier.isLightOn())
                .apply();
        applier.apply(presetIndex());
    }

    public void exit() {
        if (!isInside()) return;
        preferences.edit().putBoolean("inside", false).apply();
        PresetApplier applier = new PresetApplier(context);
        // leave things alone if another preset was picked by hand in the meantime
        if (!applier.isReady() || applier.saved().getSelectedIndex() != presetIndex()) return;
        applier.apply(preferences.getInt("previousPreset", -1));
        if (!preferences.getBoolean("previousOn", true)) applier.turnOff();
    }

    private PendingIntent pendingIntent() {
        // mutable: Play services adds the transition to the intent
        return PendingIntent.getBroadcast(context, 0,
                new Intent(context, LocationReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
    }
}
