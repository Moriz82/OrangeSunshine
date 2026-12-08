package moriz.orangesunshine.client.render.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.test.AllocationProbe;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PhaseClocksTest {
    private final PhaseClocks clocks = new PhaseClocks();
    private final SizeLevels levels = new SizeLevels();

    /** The signed phase change {@code x} wrapped to half a period on each side. */
    private static float wrapDelta(float x, int clock) {
        double period = PhaseClocks.period(clock);
        return (float) (x - period * Math.rint(x / period));
    }

    @Test
    void phaseIntegratesRate() {
        for (int k = 0; k < 60; k++) {
            clocks.request(PhaseClocks.SHIFT, 0.125f);
            clocks.advanceAll(1 / 60f);
        }
        assertEquals(0.125f, clocks.phase(PhaseClocks.SHIFT), 1e-6f);
    }

    /** Ruling P4-R13: at a fixed shader time every clock sits at its rate times that time, whatever ran before. */
    @Test
    void fixedTimeSetsEveryPhaseFromTheRate() {
        clocks.request(PhaseClocks.SHIFT, 0.125f);
        clocks.advanceAll(3.7f);
        clocks.request(PhaseClocks.SHIFT, 0.125f);
        clocks.setAllAt(2f);
        assertEquals(0.25f, clocks.phase(PhaseClocks.SHIFT), 1e-6f);
        assertEquals(0.125f, clocks.rate(PhaseClocks.SHIFT), 1e-6f);
        assertTrue(clocks.wasRequested(PhaseClocks.SHIFT));
        clocks.setAllAt(2f);
        assertEquals(0.25f, clocks.phase(PhaseClocks.SHIFT), 1e-6f, "a clock without a request holds its phase");
    }

    @Test
    void rateChangeNeverJumps() {
        clocks.request(PhaseClocks.SHIFT, 1 / 16f);
        clocks.advanceAll(2000f);
        float before = clocks.phase(PhaseClocks.SHIFT);
        clocks.request(PhaseClocks.SHIFT, 1 / 8f);
        clocks.advanceAll(1 / 60f);
        assertEquals(1 / 8f / 60f, wrapDelta(clocks.phase(PhaseClocks.SHIFT) - before, PhaseClocks.SHIFT), 1e-6f);
    }

    // Two writers, one advance at the maxAbs rate (library section 1).
    @Test
    void sharedClockAdvancesOnce() {
        float before = clocks.phase(PhaseClocks.TUNNEL_ANGLE);
        clocks.request(PhaseClocks.TUNNEL_ANGLE, 2f);
        clocks.request(PhaseClocks.TUNNEL_ANGLE, -3f);
        clocks.advanceAll(0.1f);
        assertEquals(-3f, clocks.rate(PhaseClocks.TUNNEL_ANGLE), 1e-6f);
        assertEquals(-0.3f, wrapDelta(clocks.phase(PhaseClocks.TUNNEL_ANGLE) - before, PhaseClocks.TUNNEL_ANGLE), 1e-5f);
    }

    @Test
    void phasesWrapToTheirPeriod() {
        clocks.request(PhaseClocks.TUNNEL_ANGLE, -3f);
        clocks.request(PhaseClocks.SHIFT, 0.75f);
        clocks.request(PhaseClocks.ORB, 2.5f);
        clocks.advanceAll(1f);
        assertEquals((float) (2 * Math.PI - 3), clocks.phase(PhaseClocks.TUNNEL_ANGLE), 1e-5f);
        assertEquals(0.75f, clocks.phase(PhaseClocks.SHIFT), 1e-6f);
        assertEquals(0.5f, clocks.phase(PhaseClocks.ORB), 1e-6f);
        assertEquals(2 * Math.PI, PhaseClocks.period(PhaseClocks.GEO_ANGLE), 1e-12);
        assertEquals(1.0, PhaseClocks.period(PhaseClocks.HEART), 1e-12);
        for (int clock = 0; clock < PhaseClocks.COUNT; clock++) {
            float phase = clocks.phase(clock);
            assertTrue(phase >= 0f && phase < PhaseClocks.period(clock), "clock " + clock + " phase " + phase);
        }
    }

    @Test
    void requestsClearAfterAdvance() {
        clocks.request(PhaseClocks.GEO, 0.5f);
        assertTrue(clocks.requested(PhaseClocks.GEO));
        clocks.advanceAll(0.5f);
        assertFalse(clocks.requested(PhaseClocks.GEO));
        assertTrue(clocks.wasRequested(PhaseClocks.GEO));
        // No request: the clock holds its phase and reports rate 0.
        clocks.advanceAll(0.5f);
        assertEquals(0f, clocks.rate(PhaseClocks.GEO));
        assertEquals(0.25f, clocks.phase(PhaseClocks.GEO), 1e-6f);
        assertFalse(clocks.wasRequested(PhaseClocks.GEO));
    }

    @Test
    void zeroStepHoldsPhase() {
        clocks.request(PhaseClocks.DRIFT, 0.25f);
        clocks.advanceAll(1f);
        clocks.request(PhaseClocks.DRIFT, 0.25f);
        clocks.advanceAll(0f);
        assertEquals(0.25f, clocks.phase(PhaseClocks.DRIFT), 1e-6f);
    }

    @Tag("alloc")
    @Test
    void clocksAndLevelsDoNotAllocate() {
        AllocationProbe.assertNoAllocation("clocks", () -> {
            clocks.request(PhaseClocks.SHIFT, 0.1f);
            clocks.advanceAll(0.016f);
            levels.step(SizeLevels.SYM_TILE, 2f, 0.016f);
        }, 20_000, 100_000);
    }
}
