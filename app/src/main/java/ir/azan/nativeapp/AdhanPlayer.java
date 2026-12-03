package ir.azan.nativeapp;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.audiofx.LoudnessEnhancer;
import android.net.Uri;

/**
 * Plays the selected adhan audio source. The default adhan is bundled in res/raw.
 * Every source is boosted up to the same loudness so one file is not quieter than another.
 */
public class AdhanPlayer {

    private MediaPlayer player;
    private LoudnessEnhancer boost;

    public void play(Context context, Prefs prefs, final Runnable onComplete,
                     final Runnable onError) {
        release();
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());

            String source = prefs.getAudioSource();
            if (Prefs.AUDIO_CUSTOM.equals(source) && prefs.getCustomAudioUri() != null) {
                mp.setDataSource(context, Uri.parse(prefs.getCustomAudioUri()));
            } else {
                int raw = Prefs.AUDIO_SECOND.equals(source)
                        ? R.raw.adhan_second : R.raw.adhan_default;
                AssetFileDescriptor descriptor = context.getResources()
                        .openRawResourceFd(raw);
                try {
                    mp.setDataSource(descriptor.getFileDescriptor(),
                            descriptor.getStartOffset(), descriptor.getLength());
                } finally {
                    descriptor.close();
                }
            }

            float gainDb = AudioLevel.gainDb(peakDb(context, prefs));
            float volume = prefs.getVolume();
            if (gainDb < 0f) {
                // Already louder than the target: turn it down instead of clipping.
                volume *= (float) Math.pow(10.0, gainDb / 20.0);
            }
            mp.setVolume(clamp(volume), clamp(volume));
            final float boostDb = Math.max(0f, gainDb);
            mp.setOnPreparedListener(mediaPlayer -> {
                if (boostDb > 0f) applyBoost(mediaPlayer, boostDb);
                mediaPlayer.start();
            });
            mp.setOnCompletionListener(mediaPlayer -> {
                if (onComplete != null) onComplete.run();
            });
            mp.setOnErrorListener((mediaPlayer, what, extra) -> {
                if (onError != null) onError.run();
                return true;
            });
            mp.prepareAsync();
            player = mp;
        } catch (Exception e) {
            if (onError != null) onError.run();
        }
    }

    /** Peak of the source that is about to play, or NaN when it has never been measured. */
    private static float peakDb(Context context, Prefs prefs) {
        String source = prefs.getAudioSource();
        if (Prefs.AUDIO_CUSTOM.equals(source)) {
            return prefs.getCustomAudioPeakDb();
        }
        return AudioLevel.bundledPeakDb(source);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private void applyBoost(MediaPlayer mediaPlayer, float gainDb) {
        try {
            LoudnessEnhancer enhancer = new LoudnessEnhancer(mediaPlayer.getAudioSessionId());
            enhancer.setTargetGain(Math.round(gainDb * 100f));
            enhancer.setEnabled(true);
            boost = enhancer;
        } catch (Throwable ignored) {
            // Effect not available on this device.
        }
    }

    public void release() {
        if (boost != null) {
            try {
                boost.release();
            } catch (Throwable ignored) {
                // Already released.
            }
            boost = null;
        }
        if (player == null) return;
        try {
            player.stop();
        } catch (Exception ignored) {
            // Already stopped.
        }
        try {
            player.release();
        } catch (Exception ignored) {
            // Already released.
        }
        player = null;
    }
}
