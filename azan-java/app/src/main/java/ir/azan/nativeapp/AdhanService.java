package ir.azan.nativeapp;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/** Plays the adhan in the foreground and shows the full-screen alert. */
public class AdhanService extends Service {

    public static final String ACTION_START = "ir.azan.nativeapp.action.START_ADHAN";
    public static final String ACTION_STOP = "ir.azan.nativeapp.action.STOP_ADHAN";

    private final AdhanPlayer player = new AdhanPlayer();
    private PowerManager.WakeLock wakeLock;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }

        int index = intent == null ? 0 : intent.getIntExtra(AlarmScheduler.EXTRA_PRAYER, 0);
        Prayer prayer = Prayer.fromIndex(index);
        Notifications.ensureChannels(this);

        Notification notification = Notifications.buildAdhan(this, prayer);
        startForeground(Notifications.ID_AZAN, notification);

        player.play(this, new Prefs(this), this::stopSelf, this::stopSelf);

        acquireWakeLock();
        return START_NOT_STICKY;
    }

    private void acquireWakeLock() {
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (power == null) return;
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "azan:adhan_playback");
        wakeLock.acquire(10 * 60 * 1000L);
    }

    @Override
    public void onDestroy() {
        player.release();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
