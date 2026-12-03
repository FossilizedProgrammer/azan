package ir.azan.nativeapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.content.ContextCompat;

/** Handles adhan and pre-reminder alarms. */
public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        if (AlarmScheduler.ACTION_MAINTENANCE.equals(intent.getAction())) {
            AlarmScheduler.scheduleAll(context);
            return;
        }

        Prayer prayer = Prayer.fromIndex(intent.getIntExtra(AlarmScheduler.EXTRA_PRAYER, 0));
        boolean reminder = intent.getBooleanExtra(AlarmScheduler.EXTRA_REMINDER, false);
        if (!new Prefs(context).isEnabled(prayer)) return;

        if (reminder) {
            Notifications.showReminder(context, prayer);
        } else {
            Intent service = new Intent(context, AdhanService.class)
                    .setAction(AdhanService.ACTION_START)
                    .putExtra(AlarmScheduler.EXTRA_PRAYER, prayer.index);
            if (Build.VERSION.SDK_INT >= 26) {
                ContextCompat.startForegroundService(context, service);
            } else {
                context.startService(service);
            }
        }

    }
}
