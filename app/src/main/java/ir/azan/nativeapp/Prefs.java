package ir.azan.nativeapp;

import android.content.Context;
import android.content.SharedPreferences;

/** All user settings, persisted in SharedPreferences. */
public class Prefs {

    public static final String AUDIO_SYNTH = "synth";
    public static final String AUDIO_SECOND = "second";
    public static final String AUDIO_CUSTOM = "custom";

    private static final String FILE = "azan_prefs_native_v1";

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- location

    public String getLocationName() {
        return sp.getString("location_name", "تهران");
    }

    public double getLatitude() {
        return Double.parseDouble(sp.getString("location_lat", "35.6892"));
    }

    public double getLongitude() {
        return Double.parseDouble(sp.getString("location_lng", "51.389"));
    }

    public String getTimezone() {
        return sp.getString("location_tz", "Asia/Tehran");
    }

    public void setLocation(String name, double lat, double lng) {
        sp.edit()
                .putString("location_name", name)
                .putString("location_lat", String.valueOf(lat))
                .putString("location_lng", String.valueOf(lng))
                .putString("location_tz", "Asia/Tehran")
                .apply();
    }

    // ------------------------------------------------------------------ prayer

    public boolean isEnabled(Prayer prayer) {
        return sp.getBoolean("enabled_" + prayer.key, true);
    }

    public void setEnabled(Prayer prayer, boolean enabled) {
        sp.edit().putBoolean("enabled_" + prayer.key, enabled).apply();
    }

    public boolean isHidden(Prayer prayer) {
        return sp.getBoolean("hidden_" + prayer.key, false);
    }

    public void setHidden(Prayer prayer, boolean hidden) {
        sp.edit().putBoolean("hidden_" + prayer.key, hidden).apply();
    }

    /** Minutes before the adhan for the reminder, 0 disables it. */
    public int getPreReminderMinutes() {
        return sp.getInt("pre_reminder", 0);
    }

    public void setPreReminderMinutes(int minutes) {
        sp.edit().putInt("pre_reminder", minutes).apply();
    }

    // ------------------------------------------------------------------- audio

    public float getVolume() {
        return sp.getFloat("volume", 0.7f);
    }

    public void setVolume(float volume) {
        sp.edit().putFloat("volume", Math.max(0f, Math.min(1f, volume))).apply();
    }

    public String getAudioSource() {
        return sp.getString("audio_source", AUDIO_SYNTH);
    }

    public void setAudioSource(String source) {
        sp.edit().putString("audio_source", source).apply();
    }

    public String getCustomAudioUri() {
        return sp.getString("custom_audio_uri", null);
    }

    public String getCustomAudioName() {
        return sp.getString("custom_audio_name", null);
    }

    public void setCustomAudio(String uri, String name) {
        sp.edit()
                .putString("custom_audio_uri", uri)
                .putString("custom_audio_name", name)
                .putFloat("custom_audio_peak", Float.NaN)
                .apply();
    }

    /** Measured peak of the custom file in dBFS; NaN until it is measured. */
    public float getCustomAudioPeakDb() {
        return sp.getFloat("custom_audio_peak", Float.NaN);
    }

    public void setCustomAudioPeakDb(float peakDb) {
        sp.edit().putFloat("custom_audio_peak", peakDb).apply();
    }

    // ----------------------------------------------------------------- display

    public boolean hasAskedExactAlarm() {
        return sp.getBoolean("asked_exact_alarm", false);
    }

    public void setAskedExactAlarm(boolean asked) {
        sp.edit().putBoolean("asked_exact_alarm", asked).apply();
    }
}
