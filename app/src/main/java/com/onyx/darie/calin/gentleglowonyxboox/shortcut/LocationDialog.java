package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.location.Location;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/** Sets up the place where the selected preset takes over. */
public class LocationDialog {
    private LocationDialog() {}

    public static void show(Activity activity, int presetIndex, String presetName) {
        LocationPreset location = new LocationPreset(activity);
        // Android grants these one after the other; the user taps the menu item again after each
        if (activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
            return;
        }
        if (!location.hasPermissions()) {
            Toast.makeText(activity, "Choose \"Allow all the time\", then open this again.", Toast.LENGTH_LONG).show();
            activity.requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 3);
            return;
        }

        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("latitude, longitude");
        input.setText(location.coordinates());

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Use \"" + presetName + "\" at this place")
                .setView(input)
                .setPositiveButton("Save", null)
                .setNeutralButton("Here", null)
                .setNegativeButton("Turn off", (d, which) -> location.disable())
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            try {
                LocationServices.getFusedLocationProviderClient(activity)
                        .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener((Location here) -> {
                            if (here == null) {
                                Toast.makeText(activity, "No location. Are Location and Wi-Fi on?", Toast.LENGTH_LONG).show();
                            } else {
                                input.setText(here.getLatitude() + ", " + here.getLongitude());
                            }
                        });
            } catch (SecurityException ignore) {
                Toast.makeText(activity, "Location permission missing.", Toast.LENGTH_LONG).show();
            }
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                String[] parts = input.getText().toString().split(",");
                double latitude = Double.parseDouble(parts[0].trim());
                double longitude = Double.parseDouble(parts[1].trim());
                if (parts.length != 2 || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
                    throw new NumberFormatException();
                }
                location.enable(latitude, longitude, presetIndex);
                dialog.dismiss();
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException bad) {
                Toast.makeText(activity, "Enter as: 47.61, -122.33", Toast.LENGTH_LONG).show();
            }
        });
    }
}
