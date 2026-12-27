package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.content.Context;

import com.onyx.darie.calin.gentleglowonyxboox.light.Light;
import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfiguration;
import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfigurationEditor;
import com.onyx.darie.calin.gentleglowonyxboox.onyx.Frontlight;
import com.onyx.darie.calin.gentleglowonyxboox.schedule.LightScheduler;
import com.onyx.darie.calin.gentleglowonyxboox.schedule.ScheduleEntry;
import com.onyx.darie.calin.gentleglowonyxboox.setup.Dependencies;
import com.onyx.darie.calin.gentleglowonyxboox.setup.GentleGlowApplication;
import com.onyx.darie.calin.gentleglowonyxboox.util.MutuallyExclusiveChoice;

import java.time.LocalTime;

import io.reactivex.rxjava3.disposables.Disposable;

/** Applies presets from outside the dialog: shortcuts and the location trigger. */
public class PresetApplier {
    private final Context context;
    private final Dependencies dependencies;

    public PresetApplier(Context context) {
        this.context = context.getApplicationContext();
        this.dependencies = ((GentleGlowApplication) this.context).getDependencies();
    }

    public boolean isReady() {
        return dependencies.getLight().isDeviceSupported() && Frontlight.hasPermissions();
    }

    public boolean isLightOn() {
        return dependencies.getLight().isOn();
    }

    /** The saved presets and which one was last chosen. */
    public MutuallyExclusiveChoice<LightConfiguration> saved() {
        return dependencies.getLightConfigurationEditor().getLightConfigurationChoices$().blockingFirst();
    }

    public void apply(int index) {
        if (index < 0 || index >= saved().getChoices().length) return;
        Light light = dependencies.getLight();
        LightConfigurationEditor editor = dependencies.getLightConfigurationEditor();
        light.turnOn();
        // the dialog may have left editing on: without this, the current light could overwrite a preset
        editor.getStopEditingCurrentLightConfigurationByBindingToCurrentBrightnessAndWarmthRequest$().onNext(0);
        // the editor only handles requests while observed
        Disposable subscription = editor.getLightConfigurationChoices$().subscribe();
        // the sliders may have been moved elsewhere since this app last wrote to the light
        light.forgetLastOutput();
        editor.getChooseCurrentLightConfigurationRequest$().onNext(index);
        subscription.dispose();
    }

    /** The location preset while there, otherwise what the schedule says for this time of day. */
    public void applyDefault() {
        LocationPreset location = new LocationPreset(context);
        if (location.isInside()) {
            apply(location.presetIndex());
            return;
        }
        LightScheduler scheduler = ((GentleGlowApplication) context).getScheduleDependencies().getLightScheduler();
        ScheduleEntry entry = scheduler.entryFor(LocalTime.now());
        if (entry == null) return;
        if (!entry.scheduledLightState.isOn) {
            dependencies.getLight().turnOff();
            return;
        }
        LightConfiguration[] presets = saved().getChoices();
        int index = entry.scheduledLightState.LightConfigurationIndexFallback;
        for (int i = 0; i < presets.length; i++) {
            if (presets[i].name.equals(entry.scheduledLightState.lightConfigurationNameMain)) {
                index = i;
                break;
            }
        }
        apply(index);
    }

    public void turnOff() {
        dependencies.getLight().turnOff();
    }
}
