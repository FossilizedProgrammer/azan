package ir.azan.nativeapp;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Loudness matching between adhan files. */
public class AudioLevelTest {

    @Test
    public void boostsQuietFilesUpToTheTarget() {
        assertEquals(19f, AudioLevel.gainDb(-20f), 0.01f);
        assertEquals(11f, AudioLevel.gainDb(-12f), 0.01f);
    }

    @Test
    public void leavesFilesThatAreAlreadyLoudAlone() {
        assertEquals(-0.35f, AudioLevel.gainDb(-0.65f), 0.01f);
        assertEquals(0f, AudioLevel.gainDb(-1f), 0.01f);
    }

    @Test
    public void turnsDownFilesAboveTheTarget() {
        assertEquals(-3f, AudioLevel.gainDb(2f), 0.01f);
    }

    @Test
    public void eachBundledAdhanHasItsOwnMeasuredPeak() {
        assertEquals(-0.13f, AudioLevel.bundledPeakDb("second"), 0.001f);
        assertEquals(-0.65f, AudioLevel.bundledPeakDb("synth"), 0.001f);
    }

    @Test
    public void capsTheBoostAndIgnoresUnknownFiles() {
        assertEquals(AudioLevel.MAX_BOOST_DB, AudioLevel.gainDb(-60f), 0.01f);
        assertEquals(0f, AudioLevel.gainDb(Float.NaN), 0.01f);
    }
}
