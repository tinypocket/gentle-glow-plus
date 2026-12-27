package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;

import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingEvent;

public class LocationReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        LocationPreset location = new LocationPreset(context);
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            location.register();
            return;
        }
        // debug builds only: lets arriving and leaving be tried without going anywhere
        boolean debuggable = (context.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (debuggable && "TEST_ENTER".equals(action)) {
            location.enter();
            return;
        }
        if (debuggable && "TEST_EXIT".equals(action)) {
            location.exit();
            return;
        }
        GeofencingEvent event = GeofencingEvent.fromIntent(intent);
        if (event == null || event.hasError()) return;
        if (event.getGeofenceTransition() == Geofence.GEOFENCE_TRANSITION_ENTER) location.enter();
        if (event.getGeofenceTransition() == Geofence.GEOFENCE_TRANSITION_EXIT) location.exit();
    }
}
