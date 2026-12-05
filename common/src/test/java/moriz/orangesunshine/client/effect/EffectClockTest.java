package moriz.orangesunshine.client.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EffectClockTest {
    @Test
    void timeIsContinuousAcrossTicks() {
        assertTrue(EffectClock.timeSeconds(100, 0.999f) < EffectClock.timeSeconds(101, 0f));
        assertEquals(0.05f, EffectClock.timeSeconds(101, 0) - EffectClock.timeSeconds(100, 0), 1e-4f);
    }

    @Test
    void wrapIsSeamlessForQuantizedFrequencies() {
        for (int k = 1; k <= 64; k++) {
            float f = k / 64f;
            assertEquals(Math.sin(2 * Math.PI * f * EffectClock.timeSeconds(0, 0)),
                    Math.sin(2 * Math.PI * f * EffectClock.timeSeconds(EffectClock.WRAP_TICKS - 1, 1f)), 2e-3);
        }
    }

    @Test
    void frozenTimeIsConstant() {
        assertEquals(EffectClock.timeSeconds(500, 0.5f), EffectClock.timeSeconds(500, 0.5f));
    }

    @Test
    void timeWrapsAfterWrapTicks() {
        assertEquals(EffectClock.timeSeconds(7, 0.25f), EffectClock.timeSeconds(EffectClock.WRAP_TICKS + 7L, 0.25f));
        assertEquals(4096f, EffectClock.WRAP_TICKS / 20f);
    }

    @Test
    void quantizeHzRoundsToSixtyFourths() {
        assertEquals(1f, EffectClock.quantizeHz(1f));
        assertEquals(19 / 64f, EffectClock.quantizeHz(0.3f));
        assertEquals(20 / 64f, EffectClock.quantizeHz(0.31f));
        assertEquals(0f, EffectClock.quantizeHz(0f));
        for (float hz = 0.01f; hz < 8f; hz += 0.37f) {
            float q = EffectClock.quantizeHz(hz);
            assertEquals(Math.round(q * 64f), q * 64f, 1e-4f, "not a multiple of 1/64 Hz: " + q);
            assertTrue(Math.abs(q - hz) <= 0.5f / 64f + 1e-6f, "rounded too far: " + hz + " -> " + q);
        }
    }
}
