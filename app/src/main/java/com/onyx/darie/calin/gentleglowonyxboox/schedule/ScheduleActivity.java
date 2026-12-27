package com.onyx.darie.calin.gentleglowonyxboox.schedule;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import android.widget.Switch;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import com.onyx.darie.calin.gentleglowonyxboox.R;
import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfigurationEditor;
import com.onyx.darie.calin.gentleglowonyxboox.setup.GentleGlowApplication;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;

public class ScheduleActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        lightScheduler = ((GentleGlowApplication)getApplication()).getScheduleDependencies().getLightScheduler();
        LightConfigurationEditor lightConfigurationEditor = ((GentleGlowApplication)getApplication()).getDependencies().getLightConfigurationEditor();

        scheduleEntries = lightScheduler.getSchedule().entries;

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule);

        bindScheduleSwitch();
        bindScheduleEntryList(lightConfigurationEditor);
        findViewById(R.id.use_sun_times).setOnClickListener(v -> askForSunLocation());
    }

    private void askForSunLocation() {
        EditText input = new EditText(this);
        input.setHint("latitude, longitude");
        SunLocation saved = SunLocation.load(this);
        if (saved != null) input.setText(saved.latitude + ", " + saved.longitude);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Schedule by sunrise and sunset at")
                .setView(input)
                .setPositiveButton("Use", null)
                .setNeutralButton("Here", null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> fillInHere(input));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                String[] parts = input.getText().toString().split(",");
                double latitude = Double.parseDouble(parts[0].trim());
                double longitude = Double.parseDouble(parts[1].trim());
                if (Math.abs(latitude) > 90 || Math.abs(longitude) > 180) throw new NumberFormatException();
                SunLocation.save(this, latitude, longitude);
                lightScheduler.useSunTimes();
                scheduleEntries.clear();
                scheduleEntries.addAll(lightScheduler.getSchedule().entries);
                scheduleEntryRecyclerViewAdapter.notifyDataSetChanged();
                dialog.dismiss();
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException bad) {
                Toast.makeText(this, "Enter as: 47.61, -122.33", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void fillInHere(EditText input) {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 4);
            return;
        }
        try {
            LocationServices.getFusedLocationProviderClient(this)
                    .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener(here -> {
                        if (here == null) {
                            Toast.makeText(this, "No location. Are Location and Wi-Fi on?", Toast.LENGTH_LONG).show();
                        } else {
                            input.setText(here.getLatitude() + ", " + here.getLongitude());
                        }
                    });
        } catch (SecurityException ignore) {
            Toast.makeText(this, "Location permission missing.", Toast.LENGTH_LONG).show();
        }
    }

    private void bindScheduleSwitch() {
        final Switch scheduleSwitch = findViewById(R.id.schedule_switch);
        scheduleSwitch.setChecked((lightScheduler.isOn()));

        scheduleSwitch.setOnCheckedChangeListener((compoundButton, isChecked) -> {
            if (isChecked) {
                lightScheduler.turnOn();
            } else {
                lightScheduler.turnOff();
            }
        });
    }

    private void bindScheduleEntryList(LightConfigurationEditor lightConfigurationEditor) {
        alarmRecyclerView = findViewById(R.id.schedule_recycler_view);
        alarmRecyclerView.setLayoutManager(new LinearLayoutManager(this));

        scheduleEntryRecyclerViewAdapter = new ScheduleEntryRecyclerViewAdapter(
                lightScheduler,
                lightConfigurationEditor,
                this, scheduleEntries);
        alarmRecyclerView.setAdapter(scheduleEntryRecyclerViewAdapter);

        Button addAlarmButton = findViewById(R.id.add_schedule_entry);
        addAlarmButton.setOnClickListener(v -> {
            Calendar currentTime = Calendar.getInstance();
            int initialHour = currentTime.get(Calendar.HOUR_OF_DAY);
            int initialMinute = currentTime.get(Calendar.MINUTE);

            TimePickerDialog timePicker = new TimePickerDialog(
                    ScheduleActivity.this,
                    R.style.time_picker_dialog_clock,
                    (view, selectedHour, selectedMinute) -> {
                ScheduleEntry newEntry = new ScheduleEntry(LocalTime.of(selectedHour, selectedMinute), ScheduledLightState.off());
                boolean success = lightScheduler.add(newEntry);
                if (! success)
                    return;
                scheduleEntries.add(newEntry);
                scheduleEntries.sort(Comparator.comparing(e -> e.timeOfDay));
                scheduleEntryRecyclerViewAdapter.notifyDataSetChanged();
            }, initialHour, initialMinute, true);
            timePicker.show();
        });
    }

    private RecyclerView alarmRecyclerView;
    private ScheduleEntryRecyclerViewAdapter scheduleEntryRecyclerViewAdapter;
    private LightScheduler lightScheduler;
    private ArrayList<ScheduleEntry> scheduleEntries;
}