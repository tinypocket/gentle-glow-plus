package com.onyx.darie.calin.gentleglowonyxboox.setup;

import android.app.Application;
import android.content.Context;
import android.os.Build;

import com.onyx.darie.calin.gentleglowonyxboox.autocolor.AutoColor;
import com.onyx.darie.calin.gentleglowonyxboox.onyx.Frontlight;
import com.onyx.darie.calin.gentleglowonyxboox.onyx.setup.OnyxSetup;
import com.onyx.darie.calin.gentleglowonyxboox.schedule.setup.ScheduleDependencies;

import org.lsposed.hiddenapibypass.HiddenApiBypass;

public class GentleGlowApplication extends Application {
    private Dependencies dependencies;

    public Dependencies getDependencies() { return dependencies; }

    private ScheduleDependencies scheduleDependencies;
    public ScheduleDependencies getScheduleDependencies() {
        return scheduleDependencies;
    }


    @Override
    protected void attachBaseContext(Context context) {
        super.attachBaseContext(context);
        // the Onyx SDK reflects into hidden framework APIs to find and drive the front light
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            HiddenApiBypass.addHiddenApiExemptions("");
        }
        Frontlight.injectApplicationContext(context);
        dependencies = OnyxSetup.getDependencies(context);

        scheduleDependencies = new ScheduleDependencies(context, dependencies);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        AutoColor.watchScreen(this);
        AutoColor.update(this);
    }
}
