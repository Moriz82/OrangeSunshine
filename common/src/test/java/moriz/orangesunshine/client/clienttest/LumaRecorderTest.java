package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The flash and crossing counts of the motion and dose-ramp scenarios (library section 1, ruling P4-R7). */
class LumaRecorderTest {
    private static final float DT = 1f / 60f;

    /** A one-region recorder fed {@code frames} frames of {@code luma(frame)} in its region and in its one-pixel patch. */
    private static LumaRecorder feed(int frames, java.util.function.IntFunction<Float> luma) {
        LumaRecorder rec = new LumaRecorder(1, 1, 1);
        for (int f = 0; f < frames; f++) {
            float v = luma.apply(f);
            rec.record(new float[] {v}, new float[] {v}, DT);
        }
        return rec;
    }

    @Test
    void steadyLumaHasNoFlash() {
        LumaRecorder rec = feed(120, f -> 0.4f);
        assertEquals(0f, rec.maxRegionFlashesPerSecond(0.1f));
        assertEquals(0f, rec.maxPixelCrossingsPerSecond(0.1f));
    }

    @Test
    void oneRiseIsNoFlash() {
        LumaRecorder rec = feed(120, f -> f < 60 ? 0.2f : 0.5f);
        assertEquals(0f, rec.maxRegionFlashesPerSecond(0.1f));
    }

    @Test
    void squareWaveFlashesAtItsFrequency() {
        // 5 Hz between 0.2 and 0.4: 10 opposing changes of 0.2 per second, 5 flashes.
        LumaRecorder rec = feed(240, f -> (f / 6) % 2 == 0 ? 0.2f : 0.4f);
        assertEquals(5f, rec.maxRegionFlashesPerSecond(0.1f));
        // Below the threshold nothing counts.
        assertEquals(0f, rec.maxRegionFlashesPerSecond(0.25f));
        // Each half period crosses the running mean (0.3) by more than 0.05: 10 crossings per second.
        assertEquals(10f, rec.maxPixelCrossingsPerSecond(0.05f), 1f);
    }

    @Test
    void stepAtAFrameAndDifference() {
        float[][] a = {{0.1f, 0.2f}, {0.3f, 0.2f}};
        float[][] b = {{0.1f, 0.1f}, {0.1f, 0.1f}};
        float[][] r = LumaRecorder.minus(a, b);
        assertEquals(0.1f, r[0][1], 1e-6f);
        assertEquals(0.2f, LumaRecorder.maxStep(r, 1), 1e-6f);
        assertEquals(0f, LumaRecorder.maxStep(r, 0), 1e-6f);
    }

    @Test
    void flashWindowUsesTheRecordedSeconds() {
        // A change every 12 frames. At 60 fps that is 5 changes (2 flashes) per second, but the frames took 1/30 s
        // each: a change every 0.4 s, at most 3 changes (1 flash) in any 1 s window.
        float[][] series = new float[240][1];
        float[] times = new float[240];
        for (int f = 0; f < 240; f++) {
            series[f][0] = (f / 12) % 2 == 0 ? 0.2f : 0.4f;
            times[f] = f / 30f;
        }
        assertEquals(1f, LumaRecorder.maxFlashesPerSecond(series, times, 0.1f), 1e-6f);
    }
}
