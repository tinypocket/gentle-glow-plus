package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.app.Activity;
import android.location.Address;
import android.location.Geocoder;
import android.widget.EditText;
import android.widget.Toast;

import java.io.IOException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads a location box that holds either "latitude, longitude" or a street address. */
public class PlaceInput {
    private static final Pattern COORDINATES =
            Pattern.compile("\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)\\s*");

    public interface Found {
        void at(double latitude, double longitude);
    }

    private PlaceInput() {}

    /** {latitude, longitude}, or null when the text is not a valid pair. */
    public static double[] coordinates(String text) {
        Matcher match = COORDINATES.matcher(text);
        if (!match.matches()) return null;
        double latitude = Double.parseDouble(match.group(1));
        double longitude = Double.parseDouble(match.group(2));
        if (Math.abs(latitude) > 90 || Math.abs(longitude) > 180) return null;
        return new double[]{latitude, longitude};
    }

    /**
     * Coordinates are used at once. An address is looked up and written back into the box,
     * so the match can be checked before pressing the button again.
     */
    public static void use(Activity activity, EditText input, Found found) {
        String text = input.getText().toString().trim();
        double[] pair = coordinates(text);
        if (pair != null) {
            found.at(pair[0], pair[1]);
            return;
        }
        if (text.isEmpty()) return;
        new Thread(() -> {
            Address match = null;
            try {
                List<Address> matches = new Geocoder(activity).getFromLocationName(text, 1);
                if (matches != null && !matches.isEmpty()) match = matches.get(0);
            } catch (IOException | IllegalArgumentException ignore) {
                // offline, or no geocoder
            }
            Address result = match;
            activity.runOnUiThread(() -> {
                if (result == null) {
                    Toast.makeText(activity, "Address not found. Check it and your connection.", Toast.LENGTH_LONG).show();
                    return;
                }
                input.setText(result.getLatitude() + ", " + result.getLongitude());
                Toast.makeText(activity, "Found: " + result.getAddressLine(0) + ". Press again to confirm.",
                        Toast.LENGTH_LONG).show();
            });
        }).start();
    }
}
