package ir.azan.nativeapp;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/** Schedules exact adhan and reminder alarms for the coming week. */
public final class AlarmScheduler {

    public static final String EXTRA_PRAYER = "prayer_index";
    public static final String EXTRA_REMINDER = "is_reminder";
    public static final String ACTION_MAINTENANCE = "ir.azan.nativeapp.action.MAINTENANCE";
    private static final int DAYS_AHEAD = 14;
    private static final int MAINTENANCE_CODE = 9999;

    private AlarmScheduler() {}

    public static void scheduleAll(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;

        Prefs prefs = new Prefs(context);
        TimeZone tz = TimeZone.getTimeZone(prefs.getTimezone());
        Calendar now = Calendar.getInstance(tz);
        long nowMillis = System.currentTimeMillis();

        // Clear previous alarms so disabled prayers stop ringing.
        for (int day = 0; day < DAYS_AHEAD; day++) {
            for (Prayer prayer : Prayer.values()) {
                cancel(context, requestCode(day, prayer, false));
                cancel(context, requestCode(day, prayer, true));
            }
        }

        int reminderMinutes = prefs.getPreReminderMinutes();
        for (int day = 0; day < DAYS_AHEAD; day++) {
            Calendar date = Calendar.getInstance(tz);
            date.add(Calendar.DAY_OF_MONTH, day);
            PrayerTimes times = PrayerTimes.forDate(date, prefs.getLatitude(),
                    prefs.getLongitude(), tz);

            for (Prayer prayer : Prayer.values()) {
                if (!prefs.isEnabled(prayer)) continue;
                Date when = times.timeFor(prayer);
                long at = when.getTime();
                if (at > nowMillis + 5000L) {
                    schedule(context, manager, at, prayer, false,
                            requestCode(day, prayer, false));
                }
                if (reminderMinutes > 0) {
                    long reminderAt = at - reminderMinutes * 60_000L;
                    if (reminderAt > nowMillis + 5000L) {
                        schedule(context, manager, reminderAt, prayer, true,
                                requestCode(day, prayer, true));
                    }
                }
            }
        }

        scheduleMaintenance(context, manager);
    }

    /** Refreshes the rolling schedule once a day even if the app is never opened. */
    private static void scheduleMaintenance(Context context, AlarmManager manager) {
        Intent intent = new Intent(context, AlarmReceiver.class)
                .setAction(ACTION_MAINTENANCE);
        PendingIntent pending = PendingIntent.getBroadcast(context, MAINTENANCE_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, 3);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) {
            next.add(Calendar.DAY_OF_MONTH, 1);
        }
        manager.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pending);
    }

    private static void schedule(Context context, AlarmManager manager, long at,
                                 Prayer prayer, boolean reminder, int code) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.putExtra(EXTRA_PRAYER, prayer.index);
        intent.putExtra(EXTRA_REMINDER, reminder);
        PendingIntent pending = PendingIntent.getBroadcast(context, code, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        try {
            if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
            } else if (Build.VERSION.SDK_INT >= 23) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
            } else {
                manager.setExact(AlarmManager.RTC_WAKEUP, at, pending);
            }
        } catch (SecurityException e) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
        }
    }

    private static void cancel(Context context, int code) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        PendingIntent pending = PendingIntent.getBroadcast(context, code, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (manager != null) manager.cancel(pending);
            pending.cancel();
        }
    }

    private static int requestCode(int day, Prayer prayer, boolean reminder) {
        return day * 100 + prayer.index * 2 + (reminder ? 1 : 0);
    }
}
