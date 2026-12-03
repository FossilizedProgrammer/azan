package ir.azan.nativeapp;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.SwitchCompat;

/** All app preferences. */
public class SettingsScreen implements Screen {

    private final MainActivity activity;
    private final Prefs prefs;
    private final ScrollView root;

    private interface BoolListener {
        void onChanged(boolean value);
    }

    public SettingsScreen(MainActivity activity) {
        this.activity = activity;
        this.prefs = activity.prefs();

        LinearLayout content = Ui.column(activity);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 16),
                Ui.dp(activity, 16), Ui.dp(activity, 24));

        content.addView(Ui.text(activity, "تنظیمات اذان", 28, Ui.INK, true));
        content.addView(Ui.text(activity,
                "پیکربندی مؤذن، هشدارها و میزان صدای سیستم.", 16, Ui.MUTED, false));
        content.addView(Ui.spacer(activity, 16));

        // ------------------------------------------------------------- general
        LinearLayout general = Ui.card(activity);
        general.addView(Ui.text(activity, "کنترل‌های عمومی", 19, Ui.INK, true));

        LinearLayout volumeHeader = Ui.row(activity);
        volumeHeader.addView(Ui.text(activity, "صدای اذان", 17, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView volumeValue = Ui.text(activity,
                Ui.fa(String.valueOf(Math.round(prefs.getVolume() * 100))) + "٪",
                17, Ui.GREEN_DARK, true);
        volumeHeader.addView(volumeValue);
        general.addView(volumeHeader);

        SeekBar volume = new SeekBar(activity);
        volume.setMax(100);
        volume.setMinimumHeight(Ui.dp(activity, 56));
        volume.setProgress(Math.round(prefs.getVolume() * 100));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) volumeValue.setText(Ui.fa(String.valueOf(progress)) + "٪");
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                prefs.setVolume(seekBar.getProgress() / 100f);
            }
        });
        general.addView(volume);

        content.addView(general);

        // --------------------------------------------------------------- audio
        LinearLayout audio = Ui.card(activity);
        audio.addView(Ui.text(activity, "منبع صوتی", 19, Ui.INK, true));

        final RadioGroup group = new RadioGroup(activity);
        group.setOrientation(RadioGroup.VERTICAL);

        final RadioButton synth = radio("اذان داخلی برنامه (آفلاین)");
        synth.setId(View.generateViewId());
        final RadioButton second = radio("اذان دوم (آفلاین)");
        second.setId(View.generateViewId());
        final RadioButton custom = radio("صدای بارگذاری شده سفارشی");
        custom.setId(View.generateViewId());

        group.addView(synth);
        group.addView(second);
        group.addView(custom);

        String source = prefs.getAudioSource();
        if (Prefs.AUDIO_CUSTOM.equals(source)) {
            group.check(custom.getId());
        } else if (Prefs.AUDIO_SECOND.equals(source)) {
            group.check(second.getId());
        } else {
            group.check(synth.getId());
        }

        group.setOnCheckedChangeListener((radioGroup, checkedId) -> {
            if (checkedId == synth.getId()) {
                prefs.setAudioSource(Prefs.AUDIO_SYNTH);
            } else if (checkedId == second.getId()) {
                prefs.setAudioSource(Prefs.AUDIO_SECOND);
            } else if (checkedId == custom.getId()) {
                prefs.setAudioSource(Prefs.AUDIO_CUSTOM);
                if (prefs.getCustomAudioUri() == null) {
                    activity.pickCustomAudio();
                }
            }
        });
        audio.addView(group);

        TextView upload = Ui.secondaryButton(activity, "بارگذاری فایل صوتی (کمتر از ۱۵ مگابایت)");
        upload.setOnClickListener(v -> activity.pickCustomAudio());
        audio.addView(upload);

        String customName = prefs.getCustomAudioName();
        if (customName != null) {
            audio.addView(Ui.text(activity, "فایل انتخاب‌شده: " + customName,
                    15, Ui.MUTED, false));
        }
        content.addView(audio);

        // -------------------------------------------------------------- reminder
        LinearLayout reminder = Ui.card(activity);
        reminder.addView(Ui.text(activity, "هشدار یادآوری پیش از اذان", 19, Ui.INK, true));
        reminder.addView(Ui.text(activity, "چند دقیقه قبل از اذان یادآوری شود؟",
                15, Ui.MUTED, false));
        final int[] minuteOptions = {0, 5, 10, 15, 30};
        String[] labels = {"غیرفعال (سر وقت)", "۵ دقیقه قبل", "۱۰ دقیقه قبل",
                "۱۵ دقیقه قبل", "۳۰ دقیقه قبل"};
        Spinner spinner = new Spinner(activity);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(activity,
                android.R.layout.simple_spinner_item, labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView item = (TextView) super.getView(position, convertView, parent);
                item.setTextSize(17);
                item.setTextColor(Ui.INK);
                return item;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView item = (TextView) super.getDropDownView(position, convertView, parent);
                item.setTextSize(18);
                item.setTextColor(Ui.INK);
                return item;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setMinimumHeight(Ui.dp(activity, 56));
        int selected = 0;
        for (int i = 0; i < minuteOptions.length; i++) {
            if (minuteOptions[i] == prefs.getPreReminderMinutes()) selected = i;
        }
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (prefs.getPreReminderMinutes() == minuteOptions[position]) return;
                prefs.setPreReminderMinutes(minuteOptions[position]);
                AlarmScheduler.scheduleAll(activity);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        reminder.addView(spinner);
        content.addView(reminder);

        // -------------------------------------------------------------- prayers
        LinearLayout prayers = Ui.card(activity);
        prayers.addView(Ui.text(activity, "اذان‌ها", 19, Ui.INK, true));
        prayers.addView(Ui.text(activity,
                "اذان هر نماز را فعال یا از صفحه خانه پنهان کنید.",
                15, Ui.MUTED, false));
        for (final Prayer prayer : Prayer.values()) {
            if (prayer.index > 0) prayers.addView(Ui.divider(activity));
            prayers.addView(Ui.text(activity, prayer.persian, 18, Ui.INK, true));
            addSwitchRow(prayers, "فعال", "پخش اذان و هشدار",
                    prefs.isEnabled(prayer), value -> {
                        prefs.setEnabled(prayer, value);
                        AlarmScheduler.scheduleAll(activity);
                    });
            addSwitchRow(prayers, "نمایش در خانه", "نمایش در برنامه نماز امروز",
                    !prefs.isHidden(prayer), value -> prefs.setHidden(prayer, !value));
        }
        content.addView(prayers);

        // ------------------------------------------------------------- location
        LinearLayout location = Ui.card(activity);
        location.addView(Ui.text(activity, "مکان جغرافیایی", 19, Ui.INK, true));
        location.addView(Ui.text(activity, "مکان فعلی: " + prefs.getLocationName()
                        + "\nعرض: " + prefs.getLatitude() + "  •  طول: " + prefs.getLongitude(),
                15, Ui.MUTED, false));
        TextView change = Ui.secondaryButton(activity, "تغییر مکان");
        change.setOnClickListener(v -> activity.openLocation());
        location.addView(Ui.spacer(activity, 8));
        location.addView(change);
        content.addView(location);

        // --------------------------------------------------------------- alarms
        LinearLayout alarmCard = Ui.card(activity);
        alarmCard.addView(Ui.text(activity, "هشدارها و اعلان‌ها", 19, Ui.INK, true));

        boolean exactAllowed = true;
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager manager = (AlarmManager) activity.getSystemService(Context.ALARM_SERVICE);
            exactAllowed = manager != null && manager.canScheduleExactAlarms();
        }
        TextView exactStatus = Ui.text(activity,
                exactAllowed ? "هشدار دقیق: فعال" : "هشدار دقیق: غیرفعال",
                15, exactAllowed ? Ui.GREEN_DARK : Ui.RED, true);
        alarmCard.addView(exactStatus);

        if (!exactAllowed) {
            TextView permission = Ui.primaryButton(activity, "درخواست اجازه هشدار دقیق");
            permission.setOnClickListener(v -> {
                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + activity.getPackageName()));
                try {
                    activity.startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(activity, "تنظیمات این اجازه در دسترس نیست.",
                            Toast.LENGTH_LONG).show();
                }
            });
            alarmCard.addView(permission);
        }

        TextView reschedule = Ui.secondaryButton(activity, "تنظیم مجدد هشدارها");
        reschedule.setOnClickListener(v -> {
            AlarmScheduler.scheduleAll(activity);
            Toast.makeText(activity, "هشدارها برای روزهای آینده تنظیم شد.", Toast.LENGTH_SHORT).show();
        });
        alarmCard.addView(reschedule);

        TextView notificationSettings = Ui.secondaryButton(activity, "تنظیمات اعلان برنامه");
        notificationSettings.setOnClickListener(v -> {
            Intent intent;
            if (Build.VERSION.SDK_INT >= 26) {
                intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, activity.getPackageName());
            } else {
                intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + activity.getPackageName()));
            }
            try {
                activity.startActivity(intent);
            } catch (Exception ignored) {
                // Settings screen unavailable.
            }
        });
        alarmCard.addView(notificationSettings);

        alarmCard.addView(Ui.text(activity,
                "برای پخش مطمئن اذان، برنامه را از بهینه‌سازی باتری مستثنی کنید.",
                15, Ui.MUTED, false));
        content.addView(alarmCard);

        TextView footer = Ui.text(activity, "نسخهٔ بومی جاوا — ۱.۰", 15, Ui.MUTED, false);
        footer.setGravity(Gravity.CENTER);
        content.addView(footer);
        TextView dataSource = Ui.text(activity,
                "فهرست شهرها و روستاها: iran-cities (MIT) • مختصات: SRS-GIS",
                15, Ui.MUTED, false);
        dataSource.setGravity(Gravity.CENTER);
        content.addView(dataSource);

        root = new ScrollView(activity);
        root.setBackgroundColor(Ui.CREAM);
        root.setFillViewport(true);
        root.addView(content);
    }

    private RadioButton radio(String text) {
        RadioButton button = new RadioButton(activity);
        button.setText(text);
        button.setTextSize(17);
        button.setTextColor(Ui.INK);
        button.setPadding(0, Ui.dp(activity, 10), 0, Ui.dp(activity, 10));
        return button;
    }

    private void addSwitchRow(LinearLayout parent, String title, String subtitle,
                              boolean checked, BoolListener listener) {
        LinearLayout row = Ui.row(activity);
        row.setPadding(0, Ui.dp(activity, 8), 0, Ui.dp(activity, 8));
        LinearLayout labels = Ui.column(activity);
        labels.addView(Ui.text(activity, title, 16, Ui.INK, true));
        labels.addView(Ui.text(activity, subtitle, 15, Ui.MUTED, false));
        row.addView(labels, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        SwitchCompat toggle = new SwitchCompat(activity);
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((buttonView, isChecked) -> listener.onChanged(isChecked));
        row.addView(toggle);
        parent.addView(row);
    }

    @Override
    public View getView() {
        return root;
    }
}
