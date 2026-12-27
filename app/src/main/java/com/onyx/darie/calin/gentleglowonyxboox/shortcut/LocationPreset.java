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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Places (church, home...) where a preset takes over, restoring the previous one on leaving.
 * Each preset can have one place; presets are only ever appended, so the index identifies them.
 */
public class LocationPreset {
    public static final float RADIUS_METERS = 200;
    private static final String TAG = "LocationPreset";

    private final Context context;
    private final SharedPreferences preferences;

    public LocationPreset(Context context) {
        this.context = context.getApplicationContext() == null ? context : context.getApplicationContext();
        this.preferences = this.context.getSharedPreferences("locationPreset", Context.MODE_PRIVATE);
    }

    /** Indexes of the presets that have a place. */
    public Set<Integer> places() {
        Set<Integer> places = new HashSet<>();
        if (preferences == null) return places;
        migrate();
        for (String key : preferences.getAll().keySet()) {
            if (key.startsWith("place_")) places.add(Integer.parseInt(key.substring(6)));
        }
        return places;
    }

    /** Versions up to 8.1 kept a single place. */
    private void migrate() {
        if (!preferences.contains("coordinates")) return;
        SharedPreferences.Editor editor = preferences.edit();
        int preset = preferences.getInt("preset", -1);
        if (preferences.getBoolean("enabled", false) && preset >= 0) {
            editor.putString("place_" + preset, preferences.getString("coordinates", ""));
            if (preferences.getBoolean("inside", false)) {
                editor.putBoolean("inside_" + preset, true).putInt("activePreset", preset);
            }
        }
        editor.remove("coordinates").remove("preset").remove("enabled").remove("inside").apply();
    }

    public boolean isInside() {
        for (int index : places()) {
            if (isInside(index)) return true;
        }
        return false;
    }

    private boolean isInside(int presetIndex) {
        return preferences.getBoolean("inside_" + presetIndex, false);
    }

    /** The preset of the place most recently arrived at. */
    public int presetIndex() {
        return preferences.getInt("activePreset", -1);
    }

    /** "lat, lon" of this preset's place, or empty. */
    public String coordinates(int presetIndex) {
        places();
        return preferences.getString("place_" + presetIndex, "");
    }

    public boolean hasPermissions() {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public void enable(double latitude, double longitude, int presetIndex) {
        places();
        preferences.edit()
                .putString("place_" + presetIndex, latitude + ", " + longitude)
                .remove("inside_" + presetIndex)
                .apply();
        register();
    }

    public void disable(int presetIndex) {
        places();
        LocationServices.getGeofencingClient(context)
                .removeGeofences(Collections.singletonList(String.valueOf(presetIndex)));
        preferences.edit().remove("place_" + presetIndex).remove("inside_" + presetIndex).apply();
    }

    /** Geofences are dropped on reboot and reinstall, so this is called again then. */
    public void register() {
        if (places().isEmpty() || !hasPermissions()) return;
        List<Geofence> fences = new ArrayList<>();
        for (int index : places()) {
            String[] parts = coordinates(index).split(",");
            fences.add(new Geofence.Builder()
                    .setRequestId(String.valueOf(index))
                    .setCircularRegion(Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()), RADIUS_METERS)
                    .setExpirationDuration(Geofence.NEVER_EXPIRE)
                    .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER | Geofence.GEOFENCE_TRANSITION_EXIT)
                    .build());
        }
        GeofencingRequest request = new GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofences(fences)
                .build();
        try {
            LocationServices.getGeofencingClient(context).addGeofences(request, pendingIntent())
                    .addOnSuccessListener(ignore -> Log.i(TAG, "watching " + fences.size() + " places"))
                    .addOnFailureListener(error -> Log.w(TAG, "could not watch the places", error));
        } catch (SecurityException error) {
            Log.w(TAG, "location permission missing", error);
        }
    }

    public void enter(int presetIndex) {
        if (!places().contains(presetIndex) || isInside(presetIndex)) return;
        PresetApplier applier = new PresetApplier(context);
        if (!applier.isReady()) return;
        SharedPreferences.Editor editor = preferences.edit();
        // remember what to go back to only when coming from outside every place
        if (!isInside()) {
            editor.putInt("previousPreset", applier.saved().getSelectedIndex())
                    .putBoolean("previousOn", applier.isLightOn());
        }
        editor.putBoolean("inside_" + presetIndex, true).putInt("activePreset", presetIndex).apply();
        applier.apply(presetIndex);
    }

    public void exit(int presetIndex) {
        if (!places().contains(presetIndex) || !isInside(presetIndex)) return;
        preferences.edit().remove("inside_" + presetIndex).apply();
        if (presetIndex != presetIndex()) return;
        PresetApplier applier = new PresetApplier(context);
        // leave things alone if another preset was picked by hand in the meantime
        boolean untouched = applier.isReady() && applier.saved().getSelectedIndex() == presetIndex;
        for (int other : places()) {
            if (isInside(other)) {
                preferences.edit().putInt("activePreset", other).apply();
                if (untouched) applier.apply(other);
                return;
            }
        }
        if (!untouched) return;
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
