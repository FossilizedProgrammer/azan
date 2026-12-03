package ir.azan.nativeapp;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Shown over the lock screen when a prayer time arrives. */
public class AdhanAlertActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prayer prayer = Prayer.fromIndex(getIntent().getIntExtra(AlarmScheduler.EXTRA_PRAYER, 0));
        Prefs prefs = new Prefs(this);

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

        TextView note = Ui.text(this, "صدای اذان در حال پخش است…", 15, Ui.MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, Ui.dp(this, 16), 0, 0);
        root.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.PAPER);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void closeAlert() {
        stopService(new Intent(this, AdhanService.class));
        finish();
    }

    @Override
    public void onBackPressed() {
        closeAlert();
    }
}
