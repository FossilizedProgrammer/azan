package ir.azan.nativeapp;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.nio.ByteBuffer;

/**
 * Equalises loudness between adhan files.
 *
 * <p>Phone volume is one setting for every file, so a quiet recording sounds quiet no matter
 * what. Each file is measured once (how close its loudest sample gets to full scale) and the
 * player then raises it to {@link #TARGET_PEAK_DB}, which is as loud as it can go without
 * clipping.
 */
public final class AudioLevel {

    /** Loudness the player aims for, a little below full scale to stay clean. */
    public static final float TARGET_PEAK_DB = -1f;

    /** Never boost more than this; beyond it the recording only gets distorted. */
    public static final float MAX_BOOST_DB = 20f;

    /** Peak of the bundled adhan, measured once with ffmpeg (astats peak level -0.65 dB). */
    public static final float BUNDLED_PEAK_DB = -0.65f;

    /** Peak of the second bundled adhan, measured the same way (-0.13 dB). */
    public static final float SECOND_PEAK_DB = -0.13f;

    private AudioLevel() {}

    /**
     * Gain in dB that brings a source at {@code peakDb} up to the target.
     * Zero for sources that are already loud enough, negative when they are too loud.
     */
    public static float gainDb(float peakDb) {
        if (Float.isNaN(peakDb) || Float.isInfinite(peakDb)) return 0f;
        float gain = TARGET_PEAK_DB - peakDb;
        if (gain > MAX_BOOST_DB) gain = MAX_BOOST_DB;
        if (gain < -24f) gain = -24f;
        return gain;
    }

    /**
     * Peak level of an audio file in dBFS (0 = full scale), or {@link Float#NaN}
     * when it cannot be decoded.
     */
    public static float peakDb(Context context, Uri uri) {
        if (uri == null) return Float.NaN;
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try {
            extractor.setDataSource(context, uri, null);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat candidate = extractor.getTrackFormat(i);
                String mime = candidate.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    format = candidate;
                    break;
                }
            }
            if (track < 0 || format == null) return Float.NaN;
            extractor.selectTrack(track);
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();
            return decodePeak(codec, extractor);
        } catch (Exception e) {
            return Float.NaN;
        } finally {
            if (codec != null) {
                try {
                    codec.stop();
                } catch (Exception ignored) {
                    // Never started.
                }
                try {
                    codec.release();
                } catch (Exception ignored) {
                    // Already released.
                }
            }
            extractor.release();
        }
    }

    /** Peak of a bundled adhan, which never changes. */
    public static float bundledPeakDb(String source) {
        return Prefs.AUDIO_SECOND.equals(source) ? SECOND_PEAK_DB : BUNDLED_PEAK_DB;
    }

    private static float decodePeak(MediaCodec codec, MediaExtractor extractor) {
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        final long timeoutUs = 10_000L;
        float peak = 0f;
        boolean inputDone = false;
        boolean outputDone = false;
        boolean floatSamples = false;

        while (!outputDone) {
            if (!inputDone) {
                int inIndex = codec.dequeueInputBuffer(timeoutUs);
                if (inIndex >= 0) {
                    ByteBuffer input = codec.getInputBuffer(inIndex);
                    if (input == null) break;
                    int size = extractor.readSampleData(input, 0);
                    if (size < 0) {
                        codec.queueInputBuffer(inIndex, 0, 0, 0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        inputDone = true;
                    } else {
                        codec.queueInputBuffer(inIndex, 0, size, extractor.getSampleTime(), 0);
                        extractor.advance();
                    }
                }
            }

            int outIndex = codec.dequeueOutputBuffer(info, timeoutUs);
            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat out = codec.getOutputFormat();
                int encoding = out.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ? out.getInteger(MediaFormat.KEY_PCM_ENCODING) : 2;
                floatSamples = encoding == 4; // AudioFormat.ENCODING_PCM_FLOAT
                continue;
            }
            if (outIndex < 0) continue;

            ByteBuffer output = codec.getOutputBuffer(outIndex);
            if (output != null && info.size > 0) {
                output.position(info.offset);
                output.limit(info.offset + info.size);
                if (floatSamples) {
                    while (output.remaining() >= 4) {
                        float sample = Math.abs(output.getFloat());
                        if (sample > peak) peak = sample;
                    }
                } else {
                    while (output.remaining() >= 2) {
                        float sample = Math.abs((int) output.getShort()) / 32768f;
                        if (sample > peak) peak = sample;
                    }
                }
            }
            codec.releaseOutputBuffer(outIndex, false);
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
        }

        if (peak <= 0f) return Float.NaN;
        return (float) (20.0 * Math.log10(peak));
    }
}
