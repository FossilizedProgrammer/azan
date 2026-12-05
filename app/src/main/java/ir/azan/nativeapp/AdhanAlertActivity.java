package ir.azan.nativeapp;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

/** Shown over the lock screen when a prayer time arrives. Plays the adhan on its own. */
public class AdhanAlertActivity extends AppCompatActivity {

    /** Give up restarting playback after this long; the audio may simply be finished. */
    private static final long RESTART_WINDOW_MS = 20_000L;

    private final Handler handler = new Handler();
    private Prayer prayer;
    private Prefs prefs;
    private TextView note;
    private long openedAt;
    private int restarts;
    private boolean everPlayed;
    private boolean closed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prayer = Prayer.fromIndex(getIntent().getIntExtra(AlarmScheduler.EXTRA_PRAYER, 0));
        prefs = new Prefs(this);

        // When adhan playback is disabled for this prayer, there is nothing to
        // show: dismiss immediately instead of presenting the alert screen.
        if (!prefs.isEnabled(prayer)) {
            stopService(new Intent(this, AdhanService.class));
            finish();
            return;
        }

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);

        LinearLayout root = Ui.column(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Ui.PAPER);
        root.setPadding(Ui.dp(this, 28), Ui.dp(this, 48),
                Ui.dp(this, 28), Ui.dp(this, 40));

        TextView live = Ui.text(this, "هشدار زنده • پخش بانگ اذان", 15, Ui.GREEN_DARK, true);
        live.setGravity(Gravity.CENTER);
        live.setPadding(Ui.dp(this, 14), Ui.dp(this, 7),
                Ui.dp(this, 14), Ui.dp(this, 7));
        live.setBackground(Ui.rounded(Ui.LINE, Ui.dp(this, 20)));
        root.addView(live);
        root.addView(Ui.spacer(this, 28));

        TextView mosque = Ui.text(this, "🕌", 64, Ui.GREEN, false);
        mosque.setGravity(Gravity.CENTER);
        mosque.setBackground(Ui.background(Ui.WHITE, Ui.dp(this, 90), Ui.LINE));
        LinearLayout.LayoutParams mosqueParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 130), Ui.dp(this, 130));
        mosqueParams.bottomMargin = Ui.dp(this, 24);
        root.addView(mosque, mosqueParams);

        TextView title = Ui.text(this, "زمان اذان " + prayer.persian + " فرا رسیده است",
                27, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        String location = prefs.getLocationName();
        TextView subtitle = Ui.text(this, "موقعیت فعال: " + location, 16, Ui.MUTED, false);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, Ui.dp(this, 6), 0, 0);
        root.addView(subtitle);
        root.addView(Ui.spacer(this, 36));

        TextView close = Ui.text(this, "بستن هشدار", 18, Ui.WHITE, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(Ui.dp(this, 18), Ui.dp(this, 15),
                Ui.dp(this, 18), Ui.dp(this, 15));
        close.setBackground(Ui.rounded(Ui.GREEN, Ui.dp(this, 16)));
        close.setOnClickListener(v -> closeAlert());
        root.addView(close, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        note = Ui.text(this, "صدای اذان در حال پخش است…", 15, Ui.MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, Ui.dp(this, 16), 0, 0);
        root.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.PAPER);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);

        openedAt = SystemClock.elapsedRealtime();
        startPlayback();
        handler.post(tick);
    }

    /** Never wait for a tap: the adhan starts as soon as the screen is up. */
    private void startPlayback() {
        if (prefs == null || !prefs.isEnabled(prayer)) {
            closeAlert();
            return;
        }
        if (AdhanService.isPlaying()) return;
        Intent service = new Intent(this, AdhanService.class)
                .setAction(AdhanService.ACTION_START)
                .putExtra(AlarmScheduler.EXTRA_PRAYER, prayer.index);
        ContextCompat.startForegroundService(this, service);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (closed) return;
            if (prefs != null && !prefs.isEnabled(prayer)) {
                closeAlert();
                return;
            }
            boolean playing = AdhanService.isPlaying();
            if (playing) {
                everPlayed = true;
                note.setText("صدای اذان در حال پخش است…");
            } else if (everPlayed) {
                // Playback has finished: close the alert on its own and return.
                note.setText("اذان به پایان رسید.");
                handler.removeCallbacks(this);
                closeAlert();
                return;
            } else if (SystemClock.elapsedRealtime() - openedAt < RESTART_WINDOW_MS && restarts < 3) {
                restarts++;
                note.setText("در حال آماده‌سازی صدا…");
                startPlayback();
            } else {
                note.setText("صدا پخش نشد. دکمهٔ بالا را بزنید و دوباره امتحان کنید.");
            }
            handler.postDelayed(this, 1000);
        }
    };

    private void closeAlert() {
        closed = true;
        handler.removeCallbacksAndMessages(null);
        stopService(new Intent(this, AdhanService.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        closed = true;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        closeAlert();
    }
}
