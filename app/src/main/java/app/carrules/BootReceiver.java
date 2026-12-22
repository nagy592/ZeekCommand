package app.carrules;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts the automation service after the head unit boots and after the app has been updated. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action);
        boolean updated = Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
        if (!boot && !updated) return;

        // A restart of the head unit is a fresh start, also after STOP was pressed earlier.
        if (boot) AutomationService.setStoppedByUser(context, false);
        AutomationService.ensureRunning(context, boot);
        KeepAliveJob.schedule(context);
    }
}
