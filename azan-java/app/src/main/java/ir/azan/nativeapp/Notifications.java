package ir.azan.nativeapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;

/** Notification channels and builders. */
public final class Notifications {

    public static final String CHANNEL_AZAN = "azan_channel";
    public static final String CHANNEL_REMINDER = "azan_reminder";
    public static final int ID_AZAN = 1001;
    public static final int ID_REMINDER = 1002;

    private Notifications() {}

    public static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        NotificationChannel azan = new NotificationChannel(CHANNEL_AZAN,
                context.getString(R.string.channel_azan), NotificationManager.IMPORTANCE_HIGH);
        azan.setDescription(context.getString(R.string.channel_azan_desc));
        azan.setSound(null, null);
        azan.enableVibration(false);
        azan.setBypassDnd(false);
        manager.createNotificationChannel(azan);

        NotificationChannel reminder = new NotificationChannel(CHANNEL_REMINDER,
                context.getString(R.string.channel_reminder), NotificationManager.IMPORTANCE_HIGH);
        reminder.setDescription(context.getString(R.string.channel_reminder_desc));
        AudioAttributes audio = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build();
        reminder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), audio);
        manager.createNotificationChannel(reminder);
    }

    public static Notification buildAdhan(Context context, Prayer prayer) {
        ensureChannels(context);
        PendingIntent alert = PendingIntent.getActivity(context, 50,
                new Intent(context, AdhanAlertActivity.class)
                        .putExtra(AlarmScheduler.EXTRA_PRAYER, prayer.index)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent close = PendingIntent.getService(context, 51,
                new Intent(context, AdhanService.class).setAction(AdhanService.ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(context, CHANNEL_AZAN)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("اذان " + prayer.persian)
                .setContentText("زمان اذان " + prayer.persian + " فرا رسیده است")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(alert, true)
                .setContentIntent(alert)
                .setOngoing(true)
                .setAutoCancel(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(0, "بستن هشدار", close)
                .build();
    }

    public static void showReminder(Context context, Prayer prayer) {
        ensureChannels(context);
        int minutes = new Prefs(context).getPreReminderMinutes();
        PendingIntent open = PendingIntent.getActivity(context, 52,
                new Intent(context, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(context, CHANNEL_REMINDER)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("یادآوری اذان " + prayer.persian)
                .setContentText(Ui.fa(String.valueOf(minutes))
                        + " دقیقه تا اذان " + prayer.persian + " باقی مانده است")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            try {
                manager.notify(ID_REMINDER + prayer.index, notification);
            } catch (SecurityException ignored) {
                // Notification permission was not granted.
            }
        }
    }
}
