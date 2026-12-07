package moriz.orangesunshine.client.render.backend;

import static moriz.orangesunshine.client.effect.TestFrames.only;
import static org.junit.jupiter.api.Assertions.assertEquals;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.render.fx.PhaseClocks;
import moriz.orangesunshine.effect.Effects;
import org.junit.jupiter.api.Test;

class PhotosensitivityLimitsTest {
    private final UniformTarget t = new UniformTarget();
    private final EffectFrame f = only(Effects.INCREASED_HEART_RATE);

    // The per-module loop is Task 20 `everyModuleLuminanceRateWithinLimit` (ruling P4-R9 D1).
    @Test
    void photosensitivityLimitClampsOnlyWhenSafe() {
        t.clocks().request(PhaseClocks.HEART, 6f);
        PhotosensitivityLimits.apply(f, true, t);
        t.clocks().advanceAll(1f);
        assertEquals(3f, t.clocks().rate(PhaseClocks.HEART), 1e-6f);
        t.clocks().request(PhaseClocks.HEART, 6f);
        PhotosensitivityLimits.apply(f, false, t);
        t.clocks().advanceAll(1f);
        assertEquals(6f, t.clocks().rate(PhaseClocks.HEART), 1e-6f);
    }

    @Test
    void clampKeepsSignAndScalesAnglesByTheirPeriod() {
        t.clocks().request(PhaseClocks.HEART, -7f);
        t.clocks().request(PhaseClocks.TUNNEL_ANGLE, 30f);
        t.clocks().request(PhaseClocks.GEO_ANGLE, 1f);
        PhotosensitivityLimits.apply(f, true, t);
        t.clocks().advanceAll(0.01f);
        assertEquals(-3f, t.clocks().rate(PhaseClocks.HEART), 1e-6f);
        // 3 turns per second in radians.
        assertEquals((float) (3 * 2 * Math.PI), t.clocks().rate(PhaseClocks.TUNNEL_ANGLE), 1e-4f);
        assertEquals(1f, t.clocks().rate(PhaseClocks.GEO_ANGLE), 1e-6f);
    }

    @Test
    void luminanceKeepingClocksAreNotClamped() {
        // Colour shifting and the patterning morph keep luminance (library section 1).
        t.clocks().request(PhaseClocks.SHIFT, 5f);
        PhotosensitivityLimits.apply(f, true, t);
        t.clocks().advanceAll(0.01f);
        assertEquals(5f, t.clocks().rate(PhaseClocks.SHIFT), 1e-6f);
    }
}
