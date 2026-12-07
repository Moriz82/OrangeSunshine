package moriz.orangesunshine.client.render.backend;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.render.fx.PhaseClocks;

/**
 * The 3 Hz luminance limit of ruling R23 (library sections 1 and 4.3). With {@code visual.photosensitivitySafe} on
 * (the default), no luminance-changing phase clock may run faster than 3 periods per second. The player can turn it
 * off in the config (spec line 273). The breakthrough ramps stay bound by {@code maxRate} in both cases, in the
 * director. It does not allocate.
 */
public final class PhotosensitivityLimits {
    public static final float MAX_LUMINANCE_HZ = 3f;

    private PhotosensitivityLimits() {
    }

    /**
     * When {@code safe}, clamps the requested rate of every luminance-changing clock of {@code t.clocks()} (the
     * heartbeat pulse among them) to {@link #MAX_LUMINANCE_HZ} periods per second, sign kept. The packer calls it
     * after the modules and before {@link PhaseClocks#advanceAll}. When not {@code safe} it changes nothing.
     */
    public static void apply(EffectFrame f, boolean safe, UniformTarget t) {
        if (!safe) {
            return;
        }
        PhaseClocks clocks = t.clocks();
        for (int clock = 0; clock < PhaseClocks.COUNT; clock++) {
            if (PhaseClocks.changesLuminance(clock)) {
                clocks.clampRequest(clock, (float) (MAX_LUMINANCE_HZ * PhaseClocks.period(clock)));
            }
        }
    }
}
