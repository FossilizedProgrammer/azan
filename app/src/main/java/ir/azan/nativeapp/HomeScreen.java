package ir.azan.nativeapp;

import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Date;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Dashboard: selected city, current time, countdown and the three prayer cards. */
public class HomeScreen implements Screen {

    private final MainActivity activity;
    private final Prefs prefs;
    private final ScrollView root;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView clockView;
    private TextView remainingView;
    private TextView nextNameView;
    private TextView nextTimeView;
    private TextView nextEmptyView;
    private boolean ticking;

    private final AdhanPlayer previewPlayer = new AdhanPlayer();
    private Prayer playing;
    private final Map<Prayer, ImageView> playButtons = new EnumMap<>(Prayer.class);

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            update();
            if (ticking) handler.postDelayed(this, 1000L);
        }
    };

    public HomeScreen(MainActivity activity) {
        this.activity = activity;
        this.prefs = activity.prefs();

        LinearLayout content = Ui.column(activity);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 18),
                Ui.dp(activity, 16), Ui.dp(activity, 24));

        // Selected city
        LinearLayout locationCard = Ui.column(activity);
        locationCard.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 14),
                Ui.dp(activity, 16), Ui.dp(activity, 14));
        locationCard.setBackground(Ui.background(Ui.WHITE, Ui.dp(activity, 24), 0xFFDCDCD8));
        locationCard.setClickable(true);
        locationCard.setOnClickListener(v -> activity.openLocation());

        LinearLayout locationLabel = Ui.row(activity);
        ImageView pin = new ImageView(activity);
        pin.setImageResource(R.drawable.ic_location);
        pin.setColorFilter(Ui.GREEN);
        locationLabel.addView(pin, new LinearLayout.LayoutParams(
                Ui.dp(activity, 20), Ui.dp(activity, 20)));
        TextView locationText = Ui.text(activity, "شهر منتخب شما", 16, Ui.GREEN, true);
        locationText.setPadding(Ui.dp(activity, 4), 0, 0, 0);
        locationLabel.addView(locationText);
        locationCard.addView(locationLabel);
        TextView city = Ui.text(activity, prefs.getLocationName(), 30, Ui.INK, true);
        city.setPadding(0, Ui.dp(activity, 4), 0, 0);
        locationCard.addView(city);
        locationCard.addView(Ui.text(activity, locationCountry(), 15, Ui.MUTED, false));
        TextView changeHint = Ui.text(activity, "برای تغییر شهر، لمس کنید", 15, Ui.MUTED, false);
        changeHint.setPadding(0, Ui.dp(activity, 6), 0, 0);
        locationCard.addView(changeHint);
        content.addView(locationCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(Ui.spacer(activity, 12));

        // Times card: current time, remaining, next adhan
        LinearLayout hero = Ui.card(activity);
        hero.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 14),
                Ui.dp(activity, 14), Ui.dp(activity, 14));

        clockView = addBlock(hero, "ساعت فعلی", "--:--:--",
                19, 34, 0x80F5F5F3, Ui.LINE, Ui.INK);
        remainingView = addBlock(hero, "زمان باقی‌مانده", "--:--:--",
                19, 38, 0x0D47664B, 0x2647664B, Ui.GREEN_DARK);
        content.addView(hero);

        // Next adhan: deliberately the loudest block on the screen.
        LinearLayout nextCard = Ui.column(activity);
        nextCard.setGravity(Gravity.CENTER);
        nextCard.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 12),
                Ui.dp(activity, 14), Ui.dp(activity, 12));
        nextCard.setBackground(Ui.background(NEXT_FILL, Ui.dp(activity, 22), NEXT_BORDER));

        LinearLayout nextHead = Ui.row(activity);
        nextHead.setGravity(Gravity.CENTER);
        ImageView nextIcon = new ImageView(activity);
        nextIcon.setImageResource(R.drawable.ic_clock);
        nextIcon.setColorFilter(Ui.AMBER_DARK);
        nextHead.addView(nextIcon, new LinearLayout.LayoutParams(
                Ui.dp(activity, 24), Ui.dp(activity, 24)));
        TextView nextLabel = Ui.text(activity, "اذان بعدی", 19, Ui.AMBER_DARK, true);
        nextLabel.setPadding(Ui.dp(activity, 8), 0, 0, 0);
        nextHead.addView(nextLabel);
        nextCard.addView(nextHead);

        LinearLayout nextRow = Ui.row(activity);
        nextRow.setGravity(Gravity.CENTER);
        nextRow.setPadding(0, Ui.dp(activity, 8), 0, 0);
        nextNameView = Ui.text(activity, "—", 26, Ui.AMBER_DARK, true);
        nextRow.addView(nextNameView);
        nextTimeView = Ui.text(activity, "", 40, NEXT_BORDER, true);
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeParams.setMarginStart(Ui.dp(activity, 18));
        nextRow.addView(nextTimeView, timeParams);
        nextCard.addView(nextRow);

        nextEmptyView = Ui.text(activity, "", 17, Ui.AMBER_DARK, false);
        nextEmptyView.setGravity(Gravity.CENTER);
        nextEmptyView.setPadding(0, Ui.dp(activity, 6), 0, 0);
        nextEmptyView.setVisibility(View.GONE);
        nextCard.addView(nextEmptyView);

        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nextParams.bottomMargin = Ui.dp(activity, 14);
        content.addView(nextCard, nextParams);

        // Prayer cards
        content.addView(Ui.spacer(activity, 4));
        LinearLayout heading = Ui.row(activity);
        ImageView clockIcon = new ImageView(activity);
        clockIcon.setImageResource(R.drawable.ic_clock);
        clockIcon.setColorFilter(Ui.GREEN);
        heading.addView(clockIcon, new LinearLayout.LayoutParams(
                Ui.dp(activity, 20), Ui.dp(activity, 20)));
        TextView headingText = Ui.text(activity, "برنامه نماز امروز", 17, Ui.MUTED, true);
        headingText.setPadding(Ui.dp(activity, 6), 0, 0, 0);
        heading.addView(headingText);
        content.addView(heading);
        content.addView(Ui.spacer(activity, 6));

        Calendar now = Calendar.getInstance(activity.timezone());
        PrayerTimes today = PrayerTimes.forDate(now, prefs.getLatitude(),
                prefs.getLongitude(), activity.timezone());

        boolean any = false;
        for (Prayer prayer : Prayer.values()) {
            if (prefs.isHidden(prayer)) continue;
            any = true;
            content.addView(prayerCard(prayer, today.timeFor(prayer)));
        }
        if (!any) {
            LinearLayout empty = Ui.card(activity);
            empty.addView(Ui.text(activity,
                    "هیچ اذانی برای نمایش انتخاب نشده است. از تنظیمات آن را فعال کنید.",
                    15, Ui.MUTED, false));
            content.addView(empty);
        }

        TextView footer = Ui.text(activity, "🕌  اذان", 15, Ui.MUTED, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Ui.dp(activity, 14), 0, 0);
        content.addView(footer);

        root = new ScrollView(activity);
        root.setBackgroundColor(Ui.CREAM);
        root.setFillViewport(true);
        root.addView(content);

        update();
    }

    /** Strong amber highlight so the next adhan is the first thing seen. */
    private static final int NEXT_FILL = 0xFFFFF1CF;
    private static final int NEXT_BORDER = 0xFF8A5A00;

    private String locationCountry() {
        String name = prefs.getLocationName();
        if ("موقعیت فعلی".equals(name) || "مکان من".equals(name)) return "موقعیت GPS";
        return "ایران";
    }

    private TextView addBlock(LinearLayout parent, String label, String value,
                              int labelSize, int valueSize, int fill, int border, int color) {
        LinearLayout block = Ui.column(activity);
        block.setGravity(Gravity.CENTER);
        block.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 10),
                Ui.dp(activity, 12), Ui.dp(activity, 10));
        block.setBackground(Ui.background(fill, Ui.dp(activity, 16), border));

        TextView labelView = Ui.text(activity, label, labelSize, color, true);
        labelView.setGravity(Gravity.CENTER);
        TextView valueView = Ui.text(activity, value, valueSize, color, true);
        valueView.setGravity(Gravity.CENTER);
        valueView.setPadding(0, Ui.dp(activity, 2), 0, 0);
        block.addView(labelView);
        block.addView(valueView);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Ui.dp(activity, 8);
        parent.addView(block, params);
        return valueView;
    }

    private LinearLayout prayerCard(Prayer prayer, Date time) {
        LinearLayout card = Ui.card(activity);
        card.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 10),
                Ui.dp(activity, 12), Ui.dp(activity, 10));

        LinearLayout row = Ui.row(activity);

        LinearLayout info = Ui.column(activity);
        LinearLayout nameRow = Ui.row(activity);
        nameRow.addView(Ui.text(activity, "اذان " + prayer.persian, 18, Ui.INK, true));
        if (prefs.getPreReminderMinutes() > 0) {
            TextView reminder = Ui.text(activity, "  🔔", 15, Ui.GREEN, false);
            nameRow.addView(reminder);
        }
        info.addView(nameRow);
        TextView timeView = Ui.text(activity,
                PrayerTimes.formatTime(time, activity.timezone()),
                27, Ui.INK, true);
        timeView.setPadding(0, Ui.dp(activity, 2), 0, 0);
        info.addView(timeView);
        if (prefs.getPreReminderMinutes() > 0) {
            info.addView(Ui.text(activity,
                    "یادآوری " + Ui.fa(String.valueOf(prefs.getPreReminderMinutes())) + " دقیقه قبل",
                    15, Ui.MUTED, false));
        }
        row.addView(info, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView play = new ImageView(activity);
        play.setImageResource(R.drawable.ic_play);
        play.setColorFilter(Ui.INK);
        play.setScaleType(ImageView.ScaleType.CENTER);
        play.setPadding(Ui.dp(activity, 15), Ui.dp(activity, 15),
                Ui.dp(activity, 15), Ui.dp(activity, 15));
        play.setBackground(Ui.background(Ui.PAPER, Ui.dp(activity, 12), Ui.LINE));
        play.setClickable(true);
        play.setContentDescription("پخش آزمایشی اذان " + prayer.persian);
        play.setOnClickListener(v -> togglePreview(prayer));
        LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(
                Ui.dp(activity, 56), Ui.dp(activity, 56));
        playParams.setMarginStart(Ui.dp(activity, 8));
        row.addView(play, playParams);
        playButtons.put(prayer, play);

        card.addView(row);
        return card;
    }

    private void togglePreview(Prayer prayer) {
        if (playing == prayer) {
            stopPreview();
            return;
        }
        stopPreview();
        playing = prayer;
        updatePlayButtons();
        previewPlayer.play(activity, prefs, () -> {
            playing = null;
            updatePlayButtons();
        }, () -> {
            playing = null;
            updatePlayButtons();
            Toast.makeText(activity, "پخش صدا ممکن نشد.", Toast.LENGTH_SHORT).show();
        });
    }

    private void stopPreview() {
        playing = null;
        previewPlayer.release();
        updatePlayButtons();
    }

    private void updatePlayButtons() {
        for (Map.Entry<Prayer, ImageView> entry : playButtons.entrySet()) {
            boolean active = playing == entry.getKey();
            ImageView button = entry.getValue();
            button.setImageResource(active ? R.drawable.ic_stop : R.drawable.ic_play);
            button.setColorFilter(active ? Ui.WHITE : Ui.INK);
            button.setBackground(active
                    ? Ui.rounded(Ui.GREEN, Ui.dp(activity, 12))
                    : Ui.background(Ui.PAPER, Ui.dp(activity, 12), Ui.LINE));
        }
    }

    private void update() {
        if (clockView == null) return;
        TimeZone tz = activity.timezone();
        Date now = new Date();
        clockView.setText(formatClock(now, tz));

        Calendar calendar = Calendar.getInstance(tz);
        PrayerTimes.Next next = PrayerTimes.next(calendar, prefs.getLatitude(),
                prefs.getLongitude(), tz);
        if (next == null) {
            remainingView.setText("--:--:--");
            nextNameView.setText("—");
            nextTimeView.setText("");
            nextEmptyView.setText("اذانی برای نمایش نیست");
            nextEmptyView.setVisibility(View.VISIBLE);
            return;
        }
        nextEmptyView.setVisibility(View.GONE);

        long remaining = next.time.getTime() - now.getTime();
        if (remaining < 0) remaining = 0;
        long seconds = remaining / 1000L;
        remainingView.setText(Ui.fa(String.format(Locale.US, "%02d:%02d:%02d",
                seconds / 3600L, (seconds % 3600L) / 60L, seconds % 60L)));
        nextNameView.setText("اذان " + next.prayer.persian);
        nextTimeView.setText(PrayerTimes.formatTime(next.time, tz));
    }

    private String formatClock(Date now, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTime(now);
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);
        int second = c.get(Calendar.SECOND);
        int h = hour % 12;
        if (h == 0) h = 12;
        return Ui.fa(String.format(Locale.US, "%d:%02d:%02d",
                h, minute, second));
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public void onShown() {
        if (ticking) return;
        ticking = true;
        update();
        handler.post(ticker);
    }

    @Override
    public void onHidden() {
        ticking = false;
        handler.removeCallbacks(ticker);
        stopPreview();
    }
}
