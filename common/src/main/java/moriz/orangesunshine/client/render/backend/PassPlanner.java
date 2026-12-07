package moriz.orangesunshine.client.render.backend;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.effect.Effects;

/** Chooses the screen passes of a frame from the static pass-mask table. Pure, and it does not allocate. */
public final class PassPlanner {
    private static final int BREAKTHROUGH_INDEX = Effects.BREAKTHROUGH.index();

    private PassPlanner() {
    }

    /**
     * Fills {@code out}. It ORs {@link ShaderModules#passMaskOf} over the keys with an intensity above 0, plus the
     * breakthrough mask while the director is not IDLE (library section 1, sober cost), then filters by quality. A
     * sober frame, a zero-size target and {@code OFF} give an empty plan. {@code REDUCED} gives the one reduced pass
     * when any warp, composite or temporal term is active.
     */
    public static void plan(EffectFrame frame, QualityMode mode, PassPlan out) {
        if (mode == QualityMode.OFF || frame.width() <= 0 || frame.height() <= 0 || frame.isSober()) {
            out.set(0);
            return;
        }
        int mask = 0;
        for (int index = 0; index < Effects.COUNT; index++) {
            if (frame.get(index) > 0f) {
                mask |= ShaderModules.passMaskOf(index);
            }
        }
        if (directorActive(frame)) {
            mask |= ShaderModules.passMaskOf(BREAKTHROUGH_INDEX);
        }
        if (mode == QualityMode.REDUCED) {
            mask = (mask & PassPlan.FULL_RES) != 0 ? PassPlan.REDUCED : 0;
        }
        out.set(mask);
    }

    /**
     * True while the breakthrough director is not IDLE (the complement of the director half of
     * {@link EffectFrame#isSober()}). The breakthrough layer is then planned and packed even at intensity 0.
     */
    static boolean directorActive(EffectFrame frame) {
        return frame.btPhase() != 0 || frame.worldVis() != 1f;
    }
}
