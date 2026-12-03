package ir.azan.nativeapp;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Location chooser: live GPS, bundled Iranian cities, or manual coordinates. */
public final class LocationDialog {

    private LocationDialog() {}

    public static void show(final MainActivity activity, final Prefs prefs, final Runnable onChanged) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout content = Ui.column(activity);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 20),
                Ui.dp(activity, 20), Ui.dp(activity, 24));
        content.setBackgroundColor(Ui.CREAM);

        TextView title = Ui.text(activity, "تنظیم مکان جغرافیایی", 26, Ui.INK, true);
        content.addView(title);
        TextView subtitle = Ui.text(activity,
                "انتخاب GPS، جستجوی شهر یا روستا، یا وارد کردن مختصات دستی",
                16, Ui.MUTED, false);
        content.addView(subtitle);
        content.addView(Ui.spacer(activity, 14));

        final TextView gpsButton = Ui.primaryButton(activity, "📍 استفاده از GPS زنده (خودکار)");
        content.addView(gpsButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        gpsButton.setOnClickListener(v -> {
            gpsButton.setText("در حال دریافت موقعیت...");
            gpsButton.setEnabled(false);
            activity.requestCurrentLocation(new MainActivity.LocationCallback() {
                @Override
                public void onLocation(double latitude, double longitude) {
                    prefs.setLocation("موقعیت فعلی", latitude, longitude);
                    dialog.dismiss();
                    onChanged.run();
                }

                @Override
                public void onError(String message) {
                    gpsButton.setEnabled(true);
                    gpsButton.setText("📍 استفاده از GPS زنده (خودکار)");
                    Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
                }
            });
        });

        content.addView(Ui.spacer(activity, 18));
        content.addView(Ui.label(activity, "یا جستجوی شهرها و روستاها"));

        final EditText search = new EditText(activity);
        search.setHint("جستجو…");
        search.setTextSize(18);
        search.setTextColor(Ui.INK);
        search.setHintTextColor(Ui.MUTED);
        search.setTextDirection(View.TEXT_DIRECTION_RTL);
        search.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        search.setMinimumHeight(Ui.dp(activity, 58));
        search.setSingleLine(true);
        search.setBackground(Ui.background(Ui.WHITE, Ui.dp(activity, 14), Ui.LINE));
        search.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 14),
                Ui.dp(activity, 16), Ui.dp(activity, 14));
        content.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(Ui.spacer(activity, 8));

        final TextView status = Ui.text(activity, "در حال بارگذاری فهرست مکان‌ها…",
                15, Ui.MUTED, false);
        status.setPadding(0, Ui.dp(activity, 4), 0, Ui.dp(activity, 6));
        content.addView(status);

        final LinearLayout results = Ui.column(activity);
        content.addView(results);

        final Handler main = new Handler(Looper.getMainLooper());
        final AtomicInteger sequence = new AtomicInteger();
        final boolean[] busy = {false};

        final Runnable renderPopular = () -> {
            results.removeAllViews();
            status.setText("شهرهای پرجستجو");
            status.setVisibility(View.VISIBLE);
            addMatches(activity, results, Cities.search(activity, "", 12),
                    dialog, prefs, onChanged, busy, status);
        };

        final Runnable[] runSearch = new Runnable[1];
        runSearch[0] = () -> {
            String query = search.getText().toString().trim();
            if (query.isEmpty()) {
                renderPopular.run();
                return;
            }
            if (query.length() < 2) {
                results.removeAllViews();
                status.setText("برای جستجو حداقل ۲ حرف وارد کنید.");
                status.setVisibility(View.VISIBLE);
                return;
            }
            final int token = sequence.incrementAndGet();
            status.setText("در حال جستجو…");
            status.setVisibility(View.VISIBLE);
            new Thread(() -> {
                final List<Cities.City> matches = Cities.search(activity, query, 40);
                main.post(() -> {
                    if (token != sequence.get() || !dialog.isShowing()) return;
                    results.removeAllViews();
                    if (matches.isEmpty()) {
                        status.setText("مکانی با این نام پیدا نشد.");
                        status.setVisibility(View.VISIBLE);
                        return;
                    }
                    status.setText("نتایج جستجو");
                    status.setVisibility(View.VISIBLE);
                    addMatches(activity, results, matches,
                            dialog, prefs, onChanged, busy, status);
                    if (matches.size() >= 40) {
                        results.addView(Ui.text(activity,
                                "نتایج بیشتر شد؛ نام دقیق‌تری بنویسید.", 15, Ui.MUTED, false));
                    }
                });
            }).start();
        };

        final Runnable debounced = () -> runSearch[0].run();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                main.removeCallbacks(debounced);
                main.postDelayed(debounced, 220L);
            }
        });

        new Thread(() -> {
            final List<Cities.City> popular = Cities.search(activity, "", 12);
            main.post(() -> {
                if (!search.getText().toString().trim().isEmpty()) return;
                results.removeAllViews();
                status.setText("شهرهای پرجستجو");
                status.setVisibility(View.VISIBLE);
                addMatches(activity, results, popular,
                        dialog, prefs, onChanged, busy, status);
            });
        }).start();

        content.addView(Ui.spacer(activity, 16));
        content.addView(Ui.label(activity, "یا مختصات دستی"));
        content.addView(Ui.spacer(activity, 6));

        final EditText name = input(activity, "مثلاً خانه");
        name.setText(prefs.getLocationName());
        final EditText lat = input(activity, "مثلاً 35.95");
        lat.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        lat.setText(String.valueOf(prefs.getLatitude()));
        final EditText lng = input(activity, "مثلاً 52.10");
        lng.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        lng.setText(String.valueOf(prefs.getLongitude()));

        content.addView(Ui.text(activity, "نام مکان", 15, Ui.MUTED, true));
        content.addView(name);
        content.addView(Ui.text(activity, "عرض جغرافیایی", 15, Ui.MUTED, true));
        content.addView(lat);
        content.addView(Ui.text(activity, "طول جغرافیایی", 15, Ui.MUTED, true));
        content.addView(lng);
        content.addView(Ui.spacer(activity, 10));

        TextView apply = Ui.primaryButton(activity, "اعمال مختصات");
        content.addView(apply, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        apply.setOnClickListener(v -> {
            String label = name.getText().toString().trim();
            try {
                double latitude = Double.parseDouble(lat.getText().toString().trim());
                double longitude = Double.parseDouble(lng.getText().toString().trim());
                if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
                    Toast.makeText(activity, "مختصات وارد شده معتبر نیست.", Toast.LENGTH_LONG).show();
                    return;
                }
                prefs.setLocation(label.isEmpty() ? "مکان من" : label, latitude, longitude);
                dialog.dismiss();
                onChanged.run();
            } catch (NumberFormatException e) {
                Toast.makeText(activity, "لطفاً عرض و طول جغرافیایی را درست وارد کنید.",
                        Toast.LENGTH_LONG).show();
            }
        });

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Ui.CREAM);
        scroll.addView(content);
        dialog.setContentView(scroll);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
        Window shown = dialog.getWindow();
        if (shown != null) {
            shown.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.92f));
        }
    }

    private static void addMatches(final MainActivity activity, LinearLayout results,
                                   List<Cities.City> matches, final Dialog dialog,
                                   final Prefs prefs, final Runnable onChanged,
                                   final boolean[] busy, final TextView status) {
        for (final Cities.City city : matches) {
            LinearLayout item = Ui.column(activity);
            item.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 14),
                    Ui.dp(activity, 16), Ui.dp(activity, 14));
            item.setBackground(Ui.background(Ui.WHITE, Ui.dp(activity, 14), Ui.LINE));
            item.setClickable(true);

            item.addView(Ui.text(activity, city.displayName(), 18, Ui.INK, true));
            TextView meta = Ui.text(activity, city.subtitle(), 15,
                    city.approximate ? Ui.AMBER_DARK : Ui.MUTED, false);
            meta.setPadding(0, Ui.dp(activity, 2), 0, 0);
            item.addView(meta);

            item.setOnClickListener(v -> chooseCity(activity, city, dialog, prefs,
                    onChanged, busy, status));

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = Ui.dp(activity, 6);
            results.addView(item, params);
        }
    }

    private static void chooseCity(final MainActivity activity, final Cities.City city,
                                   final Dialog dialog, final Prefs prefs,
                                   final Runnable onChanged, final boolean[] busy,
                                   final TextView status) {
        if (busy[0]) return;
        if (!city.approximate) {
            prefs.setLocation(city.displayName(), city.latitude, city.longitude);
            dialog.dismiss();
            onChanged.run();
            return;
        }

        busy[0] = true;
        status.setText("در حال دریافت مختصات دقیق…");
        status.setVisibility(View.VISIBLE);
        new Thread(() -> {
            final double[] exact = Geocode.lookup(city);
            activity.runOnUiThread(() -> {
                busy[0] = false;
                if (!dialog.isShowing()) return;
                if (exact != null) {
                    prefs.setLocation(city.displayName(), exact[0], exact[1]);
                    Toast.makeText(activity, "مختصات دقیق ثبت شد.", Toast.LENGTH_SHORT).show();
                } else {
                    prefs.setLocation(city.displayName(), city.latitude, city.longitude);
                    Toast.makeText(activity,
                            "مختصات دقیق پیدا نشد؛ مرکز شهرستان استفاده شد. می‌توانید آن را دستی اصلاح کنید.",
                            Toast.LENGTH_LONG).show();
                }
                dialog.dismiss();
                onChanged.run();
            });
        }).start();
    }

    private static EditText input(MainActivity activity, String hint) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setTextSize(18);
        field.setTextColor(Ui.INK);
        field.setHintTextColor(Ui.MUTED);
        field.setMinimumHeight(Ui.dp(activity, 58));
        field.setSingleLine(true);
        field.setBackground(Ui.background(Ui.WHITE, Ui.dp(activity, 14), Ui.LINE));
        field.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 14),
                Ui.dp(activity, 16), Ui.dp(activity, 14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Ui.dp(activity, 8);
        field.setLayoutParams(params);
        return field;
    }
}
