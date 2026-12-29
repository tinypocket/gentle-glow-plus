package com.onyx.darie.calin.gentleglowonyxboox.autocolor;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.onyx.darie.calin.gentleglowonyxboox.R;

/** How far auto color goes: the warmth by day and by night. */
public class RangeDialog {
    private RangeDialog() {}

    public static void show(Context context) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * context.getResources().getDisplayMetrics().density);
        column.setPadding(pad, pad, pad, 0);

        TextView dayLabel = new TextView(context);
        SeekBar day = slider(context, AutoColor.dayWarmth(context));
        TextView nightLabel = new TextView(context);
        SeekBar night = slider(context, AutoColor.nightWarmth(context));
        column.addView(dayLabel);
        column.addView(day);
        column.addView(nightLabel);
        column.addView(night);

        Runnable label = () -> {
            dayLabel.setText(context.getString(R.string.day_warmth, day.getProgress()));
            nightLabel.setText(context.getString(R.string.night_warmth, night.getProgress()));
        };
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                // day is never warmer than night: the other slider is pushed along
                if (bar == day && night.getProgress() < progress) night.setProgress(progress);
                if (bar == night && day.getProgress() > progress) day.setProgress(progress);
                label.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        };
        day.setOnSeekBarChangeListener(listener);
        night.setOnSeekBarChangeListener(listener);
        label.run();

        new AlertDialog.Builder(context)
                .setTitle(R.string.auto_color_range)
                .setView(column)
                .setPositiveButton(android.R.string.ok, (dialog, which) ->
                        AutoColor.setRange(context, day.getProgress(), night.getProgress()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static SeekBar slider(Context context, int value) {
        SeekBar bar = new SeekBar(context);
        bar.setMax(100);
        bar.setProgress(value);
        return bar;
    }
}
