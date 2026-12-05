package moriz.orangesunshine.substance;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import moriz.orangesunshine.test.AllocationProbe;

/** FS 3.1 timeline curve and FS 3.2 compression. */
class TimelineTest {
    private static final int[] TENS = {10, 10, 10, 10, 10};

    @Test
    void lsdSublingualTicks() {
        assertArrayEquals(new int[]{375, 1125, 4000, 4000, 30000}, new Timeline(22.5f, 67.5f, 240, 240, 1800).toTicks(1f, 1200));
    }

    @Test
    void dmtScalesUpToMinActive() {
        int[] t = new Timeline(0.5f, 2, 5, 3.5f, 35).toTicks(1f, 1200);
        assertEquals(1200, t[0] + t[1] + t[2] + t[3], 2);
        assertEquals(583, t[4]);
    }

    @Test
    void dmtPhasesMatchFeatureSpecTable() {
        assertArrayEquals(new int[]{55, 218, 545, 382, 583}, new Timeline(0.5f, 2, 5, 3.5f, 35).toTicks(1f, 1200));
    }

    @Test
    void timeScaleMultipliesAndMinActiveStillApplies() {
        assertArrayEquals(new int[]{750, 2250, 8000, 8000, 60000}, new Timeline(22.5f, 67.5f, 240, 240, 1800).toTicks(2f, 1200));
        int[] scaledDown = new Timeline(22.5f, 67.5f, 240, 240, 1800).toTicks(0.1f, 1200);
        assertEquals(1200, scaledDown[0] + scaledDown[1] + scaledDown[2] + scaledDown[3], 2);
        assertEquals(3000, scaledDown[4], "after-effects never scale up");
    }

    @Test
    void curveIsOneThroughPeak() {
        assertEquals(1f, Timeline.curve(Phase.PEAK, 10, TENS));
        assertEquals(0f, Timeline.curve(Phase.ONSET, 0, TENS));
    }

    @Test
    void curveRampsOverOnsetAndComeUpAndFallsOverOffset() {
        assertEquals(0.25f, Timeline.curve(Phase.ONSET, 5, TENS));
        assertEquals(0.5f, Timeline.curve(Phase.COMEUP, 0, TENS));
        assertEquals(0.75f, Timeline.curve(Phase.COMEUP, 5, TENS));
        assertEquals(1f, Timeline.curve(Phase.PEAK, 0, TENS));
        assertEquals(1f, Timeline.curve(Phase.OFFSET, 0, TENS));
        assertEquals(0.5f, Timeline.curve(Phase.OFFSET, 5, TENS));
        assertEquals(0f, Timeline.curve(Phase.OFFSET, 10, TENS));
        assertEquals(0f, Timeline.curve(Phase.AFTER, 3, TENS));
        assertEquals(0f, Timeline.curve(Phase.NONE, 0, TENS));
    }

    @Test
    void zeroLengthComeUpRampsOverOnsetOnly() {
        int[] lsa = new Timeline(105, 0, 270, 120, 810).toTicks(1f, 1200);
        assertEquals(0, lsa[1]);
        assertEquals(0.5f, Timeline.curve(Phase.ONSET, lsa[0] / 2, lsa), 0.001f);
    }

    @Test
    void curveTakesFractionalTicks() {
        assertEquals(0.275f, Timeline.curve(Phase.ONSET, 5.5f, TENS), 1e-6f);
        assertEquals(0.45f, Timeline.curve(Phase.OFFSET, 5.5f, TENS), 1e-6f);
        assertEquals(1f, Timeline.curve(Phase.COMEUP, 10.5f, TENS), "clamped past the end of the come-up");
    }

    /** FS 4.9 mark ‡: after-only effects use the after-effects, 1 at their start and 0 at their end. */
    @Test
    void afterCurveFallsOverTheAfterEffects() {
        assertEquals(1f, Timeline.afterCurve(Phase.AFTER, 0, TENS));
        assertEquals(0.45f, Timeline.afterCurve(Phase.AFTER, 5.5f, TENS), 1e-6f);
        assertEquals(0f, Timeline.afterCurve(Phase.AFTER, 10, TENS));
        for (Phase phase : new Phase[]{Phase.NONE, Phase.ONSET, Phase.COMEUP, Phase.PEAK, Phase.OFFSET}) {
            assertEquals(0f, Timeline.afterCurve(phase, 3, TENS), phase.name());
        }
        assertEquals(0f, Timeline.afterCurve(Phase.AFTER, 0, new int[]{10, 10, 10, 10, 0}), "no after-effects");
    }

    @Tag("alloc")
    @Test
    void curveDoesNotAllocate() {
        int[] ticks = new Timeline(22.5f, 67.5f, 240, 240, 1800).toTicks(1f, 1200);
        Phase[] phases = Phase.values();
        AllocationProbe.assertNoAllocation("curve", () -> {
            for (Phase phase : phases) {
                Timeline.curve(phase, 100.5f, ticks);
                Timeline.afterCurve(phase, 100.5f, ticks);
            }
        }, 20_000, 100_000);
    }
}
