package ir.azan.nativeapp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small view-building helpers that keep the UI consistent. */
public final class Ui {

    public static final int CREAM = Color.rgb(0xF5, 0xF5, 0xF3);
    public static final int PAPER = Color.rgb(0xF9, 0xF9, 0xF7);
    public static final int WHITE = Color.WHITE;
    public static final int GREEN = Color.rgb(0x47, 0x66, 0x4B);
    public static final int GREEN_DARK = Color.rgb(0x2F, 0x4A, 0x35);
    public static final int GOLD = Color.rgb(0x8A, 0x64, 0x00);
    public static final int AMBER_DARK = Color.rgb(0x7A, 0x4A, 0x00);
    public static final int INK = Color.rgb(0x12, 0x12, 0x12);
    public static final int MUTED = Color.rgb(0x4C, 0x52, 0x4C);
    public static final int LINE = Color.rgb(0xD7, 0xD7, 0xD1);
    public static final int RED = Color.rgb(0x9A, 0x2E, 0x24);

    /** No app text smaller than this: the app is designed for an elderly user. */
    private static final float MIN_TEXT_SP = 15f;

    private Ui() {}

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static String fa(String text) {
        if (text == null) return "";
        char[] digits = {'۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'};
        StringBuilder sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            sb.append(c >= '0' && c <= '9' ? digits[c - '0'] : c);
        }
        return sb.toString();
    }

    public static GradientDrawable background(int fill, float radiusDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(radiusDp);
        if (strokeColor != 0) drawable.setStroke((int) radiusDp > 0 ? 2 : 0, strokeColor);
        return drawable;
    }

    public static GradientDrawable rounded(int fill, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(radiusDp);
        return drawable;
    }

    public static TextView text(Context context, String value, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(Math.max(sizeSp, MIN_TEXT_SP));
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        view.setLineSpacing(dp(context, 4), 1.05f);
        view.setGravity(Gravity.START);
        return view;
    }

    public static TextView label(Context context, String value) {
        TextView view = text(context, value, 15, MUTED, true);
        view.setLetterSpacing(0.03f);
        return view;
    }

    public static TextView faText(Context context, String value, float sizeSp, int color, boolean bold) {
        return text(context, fa(value), sizeSp, color, bold);
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public static LinearLayout card(Context context) {
        LinearLayout card = column(context);
        card.setPadding(dp(context, 18), dp(context, 18), dp(context, 18), dp(context, 18));
        card.setBackground(background(WHITE, dp(context, 20), LINE));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(context, 12);
        card.setLayoutParams(params);
        return card;
    }

    public static void addCard(LinearLayout parent, View card) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(parent.getContext(), 12);
        parent.addView(card, params);
    }

    public static TextView primaryButton(Context context, String value) {
        TextView button = text(context, value, 17, WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 16));
        button.setBackground(rounded(GREEN, dp(context, 16)));
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    public static TextView secondaryButton(Context context, String value) {
        TextView button = text(context, value, 17, INK, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 16));
        button.setBackground(background(WHITE, dp(context, 16), LINE));
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    public static TextView chip(Context context, String value, boolean active) {
        TextView chip = text(context, value, 15, active ? WHITE : INK, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10));
        chip.setBackground(active ? rounded(GREEN, dp(context, 20))
                : background(WHITE, dp(context, 20), LINE));
        chip.setClickable(true);
        return chip;
    }

    public static View divider(Context context) {
        View view = new View(context);
        view.setBackgroundColor(LINE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 1)));
        params.topMargin = dp(context, 10);
        params.bottomMargin = dp(context, 10);
        view.setLayoutParams(params);
        return view;
    }

    public static View spacer(Context context, int heightDp) {
        View view = new View(context);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, heightDp)));
        return view;
    }

    public static void setMargins(View view, int left, int top, int right, int bottom) {
        ViewGroup.LayoutParams raw = view.getLayoutParams();
        if (raw instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) raw;
            params.setMargins(left, top, right, bottom);
            view.setLayoutParams(params);
        }
    }
}
