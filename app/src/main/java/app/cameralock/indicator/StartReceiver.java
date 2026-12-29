package app.cameralock.indicator;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts the indicator as soon as the device boots, and again after an app update. */
public class StartReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            IndicatorService.migrateSettings(context);
        }
        if ((Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action))
                && IndicatorService.isEnabled(context)) {
            IndicatorService.startFromBackground(context);
        }
    }
}
