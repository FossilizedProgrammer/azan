package ir.azan.nativeapp;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;

/** Plays the selected adhan audio source. The default adhan is bundled in res/raw. */
public class AdhanPlayer {

    private MediaPlayer player;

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
                AssetFileDescriptor descriptor = context.getResources()
                        .openRawResourceFd(R.raw.adhan_default);
                try {
                    mp.setDataSource(descriptor.getFileDescriptor(),
                            descriptor.getStartOffset(), descriptor.getLength());
                } finally {
                    descriptor.close();
                }
            }

            float volume = prefs.getVolume();
            mp.setVolume(volume, volume);
            mp.setOnPreparedListener(mediaPlayer -> mediaPlayer.start());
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

    public void release() {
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
