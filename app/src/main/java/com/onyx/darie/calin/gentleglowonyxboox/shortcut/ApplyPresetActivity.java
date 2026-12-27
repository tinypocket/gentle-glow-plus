package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.onyx.darie.calin.gentleglowonyxboox.FrontLightWarmthBrightnessDialog;
import com.onyx.darie.calin.gentleglowonyxboox.light.Light;
import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfiguration;
import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfigurationEditor;
import com.onyx.darie.calin.gentleglowonyxboox.onyx.Frontlight;
import com.onyx.darie.calin.gentleglowonyxboox.setup.Dependencies;
import com.onyx.darie.calin.gentleglowonyxboox.setup.GentleGlowApplication;

import io.reactivex.rxjava3.disposables.Disposable;

/** Invisible activity behind a home screen shortcut: applies a preset and closes. */
public class ApplyPresetActivity extends Activity {
    public static final String EXTRA_PRESET_INDEX = "PRESET_INDEX";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        apply(getIntent().getIntExtra(EXTRA_PRESET_INDEX, -1));
        finish();
    }

    private void apply(int index) {
        if (index < 0 || index >= LightConfiguration.getPresets().length) return;

        Dependencies dependencies = ((GentleGlowApplication) getApplication()).getDependencies();
        Light light = dependencies.getLight();
        if (!light.isDeviceSupported() || !Frontlight.hasPermissions()) {
            // the dialog explains what is missing
            startActivity(new Intent(this, FrontLightWarmthBrightnessDialog.class));
            return;
        }

        light.turnOn();
        LightConfigurationEditor editor = dependencies.getLightConfigurationEditor();
        // the dialog may have left editing on: without this, the current light could overwrite a preset
        editor.getStopEditingCurrentLightConfigurationByBindingToCurrentBrightnessAndWarmthRequest$().onNext(0);
        // the editor only handles requests while observed
        Disposable subscription = editor.getLightConfigurationChoices$().subscribe();
        // the sliders may have been moved elsewhere since this app last wrote to the light
        light.forgetLastOutput();
        editor.getChooseCurrentLightConfigurationRequest$().onNext(index);
        subscription.dispose();
    }
}
