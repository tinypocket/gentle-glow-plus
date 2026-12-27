package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.onyx.darie.calin.gentleglowonyxboox.FrontLightWarmthBrightnessDialog;

/** Invisible activity behind a home screen shortcut: applies a preset and closes. */
public class ApplyPresetActivity extends Activity {
    public static final String EXTRA_PRESET_INDEX = "PRESET_INDEX";
    /** Instead of an index: whatever fits the current time and place. */
    public static final int DEFAULT_PRESET = -2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int index = getIntent().getIntExtra(EXTRA_PRESET_INDEX, -1);
        PresetApplier applier = new PresetApplier(this);
        if (!applier.isReady()) {
            // the dialog explains what is missing
            startActivity(new Intent(this, FrontLightWarmthBrightnessDialog.class));
        } else if (index == DEFAULT_PRESET) {
            applier.applyDefault();
        } else {
            applier.apply(index);
        }
        finish();
    }
}
