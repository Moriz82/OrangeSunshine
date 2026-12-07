package moriz.orangesunshine.client.render.fx;

import static moriz.orangesunshine.client.effect.EffectFrame.FLAG_EYES_CLOSED;
import static moriz.orangesunshine.client.effect.TestFrames.withFlags;
import static moriz.orangesunshine.client.effect.TestFrames.withPhase;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.BT_PHASE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.CENTRE_DARK;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.DARKEN;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.EDGE_MIX;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.GEO_ALPHA;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.GREY_LIFT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.HAZE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.INTERNAL_ALPHA;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.RECURSION_DISC;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.SCENE_DIM;
import static moriz.orangesunshine.client.render.backend.UberLayout.Composite.WORLD_VIS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.client.render.backend.UniformTarget;
import org.junit.jupiter.api.Test;

class WorldVisibilityLimitsTest {
    private final UniformTarget t = new UniformTarget();

    private float comp(int offset) {
        return t.buffer(UniformTarget.COMPOSITE).getFloat(offset);
    }

    private void set(int offset, float v) {
        t.set(UniformTarget.COMPOSITE, offset, v);
    }

    @Test
    void capsOutsideBreakthrough() {
        for (int phase : new int[] {0, 5}) {
            t.clearAll();
            set(GEO_ALPHA, 0.9f);
            set(SCENE_DIM, 0.1f);
            set(EDGE_MIX, 0.8f);
            set(CENTRE_DARK, 0.2f);
            set(RECURSION_DISC, 1f);
            set(WORLD_VIS, 1f);
            WorldVisibilityLimits.apply(withPhase(phase), t);
            assertEquals(0.6f, comp(GEO_ALPHA), 1e-6f);
            assertEquals(0.45f, comp(SCENE_DIM), 1e-6f);
            assertEquals(0.5f, comp(EDGE_MIX), 1e-6f);
            assertEquals(0.15f, comp(CENTRE_DARK), 1e-6f);
            assertEquals(0.75f, comp(RECURSION_DISC), 1e-6f);
            assertEquals(1f, comp(WORLD_VIS));
        }
    }

    @Test
    void noCapsDuringBreakthrough() {
        for (int phase = 1; phase <= 4; phase++) {
            t.clearAll();
            set(GEO_ALPHA, 0.9f);
            set(EDGE_MIX, 0.8f);
            set(SCENE_DIM, 0.1f);
            set(DARKEN, 0.95f);
            set(WORLD_VIS, 0f);
            WorldVisibilityLimits.apply(withPhase(phase), t);
            assertEquals(0.9f, comp(GEO_ALPHA), 1e-6f);
            assertEquals(0.8f, comp(EDGE_MIX), 1e-6f);
            assertEquals(0.1f, comp(SCENE_DIM), 1e-6f);
            assertEquals(0.95f, comp(DARKEN), 1e-6f);
            assertEquals(0f, comp(WORLD_VIS));
        }
    }

    @Test
    void eyesClosedIsExempt() {
        set(INTERNAL_ALPHA, 1f);
        WorldVisibilityLimits.apply(withFlags(FLAG_EYES_CLOSED), t);
        assertEquals(1f, comp(INTERNAL_ALPHA), 1e-6f);
    }

    @Test
    void unwrittenFieldsStayUnwritten() {
        WorldVisibilityLimits.apply(withPhase(0), t);
        assertEquals(0, t.writesSinceClear());
        assertFalse(t.isWritten(UniformTarget.COMPOSITE, SCENE_DIM));
    }

    @Test
    void spinCappedOutsideBreakthrough() {
        assertEquals(3f, WorldVisibilityLimits.spinRate(withPhase(0), 4f), 1e-6f);
        assertEquals(-3f, WorldVisibilityLimits.spinRate(withPhase(5), -4f), 1e-6f);
        assertEquals(2f, WorldVisibilityLimits.spinRate(withPhase(0), 2f), 1e-6f);
        assertEquals(4f, WorldVisibilityLimits.spinRate(withPhase(2), 4f), 1e-6f);
    }

    @Test
    void darkColourStageIsScaledIntoBand() {
        set(DARKEN, 0.95f);
        set(EDGE_MIX, 0.5f);
        set(SCENE_DIM, 0.45f);
        float before = WorldVisibilityLimits.colourStageMean(0.95f, 0f, 0f, 0.5f, 0.45f);
        assertTrue(before < WorldVisibilityLimits.MEAN_MIN, "test setup is not below the band: " + before);
        WorldVisibilityLimits.apply(withPhase(0), t);
        float after = WorldVisibilityLimits.colourStageMean(comp(DARKEN), comp(GREY_LIFT), comp(HAZE), comp(EDGE_MIX), comp(SCENE_DIM));
        assertTrue(after >= WorldVisibilityLimits.MEAN_MIN - 1e-4f, "mean " + after);
        // Scaled together: the ratio of darken to edge mix stays.
        assertEquals(0.95f / 0.5f, comp(DARKEN) / comp(EDGE_MIX), 1e-3f);
        assertTrue(comp(DARKEN) < 0.95f);
    }

    @Test
    void brightColourStageIsScaledIntoBand() {
        set(GREY_LIFT, 1f);
        set(HAZE, 1f);
        float before = WorldVisibilityLimits.colourStageMean(0f, 1f, 1f, 0f, 1f);
        assertTrue(before > WorldVisibilityLimits.MEAN_MAX, "test setup is not above the band: " + before);
        WorldVisibilityLimits.apply(withPhase(5), t);
        float after = WorldVisibilityLimits.colourStageMean(comp(DARKEN), comp(GREY_LIFT), comp(HAZE), comp(EDGE_MIX), 1f);
        assertTrue(after <= WorldVisibilityLimits.MEAN_MAX + 1e-4f, "mean " + after);
        assertEquals(comp(GREY_LIFT), comp(HAZE), 1e-6f);
        assertFalse(t.isWritten(UniformTarget.COMPOSITE, DARKEN));
    }

    @Test
    void colourStageInBandIsUnchanged() {
        // The section 4.1 values at intensity 1: brightness alteration and colour suppression together.
        set(DARKEN, 0.45f);
        set(GREY_LIFT, 0.15f);
        set(HAZE, 0.5f);
        WorldVisibilityLimits.apply(withPhase(0), t);
        assertEquals(0.45f, comp(DARKEN), 1e-6f);
        assertEquals(0.15f, comp(GREY_LIFT), 1e-6f);
        assertEquals(0.5f, comp(HAZE), 1e-6f);
    }

    @Test
    void btPhaseFieldIsNotTheGate() {
        // The gate reads the frame, not the uniform.
        set(BT_PHASE, 2f);
        set(GEO_ALPHA, 0.9f);
        WorldVisibilityLimits.apply(withPhase(0), t);
        assertEquals(0.6f, comp(GEO_ALPHA), 1e-6f);
    }
}
