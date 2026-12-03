package ir.azan.nativeapp;

import android.Manifest;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.TimeZone;

/** Native Java version of the Azan prayer scheduler. */
public class MainActivity extends AppCompatActivity {

    public static final int TAB_HOME = 0;
    public static final int TAB_SETTINGS = 1;

    private static final long IDLE_RESET_MS = 15_000L;

    private Prefs prefs;
    private FrameLayout content;
    private LinearLayout navBar;
    private Screen currentScreen;
    private int currentTab = TAB_HOME;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable idleReset = new Runnable() {
        @Override
        public void run() {
            if (currentTab != TAB_HOME) showTab(TAB_HOME);
        }
    };

    private LocationCallback pendingLocation;
    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                LocationCallback callback = pendingLocation;
                pendingLocation = null;
                if (callback == null) return;
                if (granted) {
                    fetchLocation(callback);
                } else {
                    callback.onError("دسترسی به موقعیت رد شد. لطفاً یک شهر را دستی انتخاب کنید.");
                }
            });

    private final ActivityResultLauncher<String[]> audioPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {
                    // Some providers do not support persistable permissions.
                }
                String name = "فایل صوتی سفارشی";
                long size = -1;
                try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                        if (nameIndex >= 0) name = cursor.getString(nameIndex);
                        if (sizeIndex >= 0) size = cursor.getLong(sizeIndex);
                    }
                } catch (Exception ignored) {
                    // Keep the fallback name.
                }
                if (size > 15L * 1024 * 1024) {
                    Toast.makeText(this, "فایل باید کمتر از ۱۵ مگابایت باشد.", Toast.LENGTH_LONG).show();
                    return;
                }
                prefs.setCustomAudio(uri.toString(), name);
                prefs.setAudioSource(Prefs.AUDIO_CUSTOM);
                Toast.makeText(this, "صدای سفارشی با موفقیت بارگذاری شد!", Toast.LENGTH_SHORT).show();
                rebuildCurrentTab();
                measureCustomAudio(uri);
            });

    public interface LocationCallback {
        void onLocation(double latitude, double longitude);

        void onError(String message);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);

        LinearLayout root = Ui.column(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Ui.CREAM);
        root.setFitsSystemWindows(true);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navBar = Ui.row(this);
        navBar.setBackgroundColor(Ui.WHITE);
        navBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 6),
                Ui.dp(this, 8), Ui.dp(this, 6));
        root.addView(navBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);

        showTab(TAB_HOME);
        AlarmScheduler.scheduleAll(this);
        requestNotificationPermission();
        maybePromptExactAlarmPermission();
    }

    public Prefs prefs() {
        return prefs;
    }

    public TimeZone timezone() {
        return TimeZone.getTimeZone(prefs.getTimezone());
    }

    public void showTab(int tab) {
        if (tab != TAB_SETTINGS) tab = TAB_HOME;

        if (currentScreen != null) currentScreen.onHidden();
        content.removeAllViews();

        if (tab == TAB_SETTINGS) {
            currentScreen = new SettingsScreen(this);
        } else {
            tab = TAB_HOME;
            currentScreen = new HomeScreen(this);
        }

        currentTab = tab;
        content.addView(currentScreen.getView(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildNav();
        currentScreen.onShown();
        resetIdleTimer();
    }

    public void rebuildCurrentTab() {
        showTab(currentTab);
    }

    public void openLocation() {
        LocationDialog.show(this, prefs, this::onLocationChanged);
    }

    public void onLocationChanged() {
        AlarmScheduler.scheduleAll(this);
        rebuildCurrentTab();
    }

    public void pickCustomAudio() {
        audioPicker.launch(new String[]{"audio/*"});
    }

    /** Measures the chosen file in the background so playback can raise it to full loudness. */
    private void measureCustomAudio(final Uri uri) {
        new Thread(() -> {
            float peak = AudioLevel.peakDb(getApplicationContext(), uri);
            prefs.setCustomAudioPeakDb(peak);
        }, "adhan-audio-peak").start();
    }

    public void requestCurrentLocation(LocationCallback callback) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            pendingLocation = callback;
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }
        fetchLocation(callback);
    }

    private void fetchLocation(final LocationCallback callback) {
        final LocationManager manager =
                (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) {
            callback.onError("موقعیت‌یاب در دسترس نیست.");
            return;
        }

        Location best = null;
        for (String provider : manager.getProviders(true)) {
            try {
                Location candidate = manager.getLastKnownLocation(provider);
                if (candidate != null && (best == null
                        || candidate.getTime() > best.getTime())) {
                    best = candidate;
                }
            } catch (SecurityException ignored) {
                // Permission was checked above.
            }
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < 10 * 60 * 1000L) {
            callback.onLocation(best.getLatitude(), best.getLongitude());
            return;
        }

        final boolean[] finished = {false};
        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                if (finished[0]) return;
                finished[0] = true;
                try {
                    manager.removeUpdates(this);
                } catch (Exception ignored) {
                    // Nothing to clean up.
                }
                callback.onLocation(location.getLatitude(), location.getLongitude());
            }

            @Override
            public void onProviderDisabled(@NonNull String provider) {}

            @Override
            public void onProviderEnabled(@NonNull String provider) {}

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {}
        };

        handler.postDelayed(() -> {
            if (finished[0]) return;
            finished[0] = true;
            try {
                manager.removeUpdates(listener);
            } catch (Exception ignored) {
                // Nothing to clean up.
            }
            callback.onError("سیگنال GPS در دسترس نیست. لطفاً یک شهر را دستی انتخاب کنید.");
        }, 25_000L);

        try {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, listener,
                    Looper.getMainLooper());
            manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0, 0, listener,
                    Looper.getMainLooper());
        } catch (Exception e) {
            if (finished[0]) return;
            finished[0] = true;
            callback.onError("دسترسی به موقعیت امکان‌پذیر نبود.");
        }
    }

    private void buildNav() {
        navBar.removeAllViews();
        addNavItem(TAB_HOME, "خانه");
        addNavItem(TAB_SETTINGS, "تنظیمات");
    }

    private void addNavItem(int tab, String label) {
        boolean active = currentTab == tab;
        LinearLayout item = Ui.column(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        if (active) {
            item.setBackground(Ui.rounded(0x1F47664B, Ui.dp(this, 16)));
        }

        android.widget.ImageView iconView = new android.widget.ImageView(this);
        iconView.setImageResource(tab == TAB_HOME ? R.drawable.ic_home : R.drawable.ic_settings);
        iconView.setColorFilter(active ? Ui.GREEN : Ui.MUTED);
        item.addView(iconView, new LinearLayout.LayoutParams(
                Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView labelView = Ui.text(this, label, 15, active ? Ui.GREEN_DARK : Ui.MUTED, true);
        labelView.setGravity(Gravity.CENTER);
        labelView.setPadding(0, Ui.dp(this, 2), 0, 0);
        item.addView(labelView);

        item.setOnClickListener(v -> showTab(tab));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        navBar.addView(item, params);
    }

    private void resetIdleTimer() {
        handler.removeCallbacks(idleReset);
        handler.postDelayed(idleReset, IDLE_RESET_MS);
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
            resetIdleTimer();
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    public void onBackPressed() {
        if (currentTab != TAB_HOME) {
            showTab(TAB_HOME);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AlarmScheduler.scheduleAll(this);
        if (currentScreen != null) currentScreen.onShown();
        resetIdleTimer();
    }

    @Override
    protected void onPause() {
        if (currentScreen != null) currentScreen.onHidden();
        handler.removeCallbacks(idleReset);
        super.onPause();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }
    }

    private void maybePromptExactAlarmPermission() {
        if (Build.VERSION.SDK_INT < 31) return;
        AlarmManager manager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (manager == null || manager.canScheduleExactAlarms()) return;
        if (prefs.hasAskedExactAlarm()) return;
        prefs.setAskedExactAlarm(true);
        new AlertDialog.Builder(this)
                .setTitle("اجازه هشدار دقیق")
                .setMessage("برای پخش اذان دقیقاً سر وقت، اجازه «هشدار و یادآور» لازم است. "
                        + "همچنین بهتر است این برنامه از بهینه‌سازی باتری مستثنی شود.")
                .setPositiveButton("اجازه دادن", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName()));
                    try {
                        startActivity(intent);
                    } catch (Exception ignored) {
                        // The settings screen may be unavailable on some devices.
                    }
                })
                .setNegativeButton("بعداً", null)
                .show();
    }
}
