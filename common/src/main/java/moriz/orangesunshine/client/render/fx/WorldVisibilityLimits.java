package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.render.backend.UberLayout;
import moriz.orangesunshine.client.render.backend.UniformTarget;

/**
 * Keeps the world visible outside a breakthrough (library sections 1 and 4.4, decision 5 amended by P4-R5). The
 * packer calls {@link #apply} after the modules and before the photosensitivity limit. It does not allocate.
 */
public final class WorldVisibilityLimits {
    public static final float GEO_ALPHA_CAP = 0.6f;
    /** In h. */
    public static final float RECURSION_DISC_CAP = 0.75f;
    public static final float SCENE_DIM_MIN = 0.45f;
    public static final float EDGE_MIX_CAP = 0.5f;
    /** In h. */
    public static final float CENTRE_DARK_CAP = 0.15f;
    /** Visual-disconnection spin in degrees per second. */
    public static final float SPIN_CAP_DEG = 3f;
    /** The colour-stage mean luminance band. */
    public static final float MEAN_MIN = 0.08f;
    public static final float MEAN_MAX = 0.85f;

    /*
     * Model of the colour stage's effect on the mean luminance, applied to a reference scene. The constants are
     * provisional estimates (Task 4 reading of library section 4.4), to be checked by the Task 6 calibration shots.
     */
    /** Mean luminance of the reference scene. */
    static final float REF_MEAN = 0.5f;
    /** Grey lift moves toward grey 0.6 (library, colour suppression). */
    static final float GREY_TARGET = 0.6f;
    /** Haze lifts toward a light neutral colour. */
    static final float HAZE_TARGET = 0.9f;
    /** Mean luminance of the edge layer of visual disconnection (thin light lines on dark). */
    static final float EDGE_MEAN = 0.1f;
    private static final int SEARCH_STEPS = 24;

    private static final int C = UniformTarget.COMPOSITE;

    private WorldVisibilityLimits() {
    }

    /** True when the caps apply: the director is IDLE (0) or in AFTERGLOW (5). */
    public static boolean capsApply(EffectFrame f) {
        int phase = f.btPhase();
        return phase == 0 || phase == 5;
    }

    /**
     * While {@code f.btPhase()} is 0 or 5, caps {@code GeoAlpha}, {@code RecursionDisc}, {@code EdgeMix} and
     * {@code CentreDark}, raises {@code SceneDim} to its floor, keeps {@code WorldVis} at 1, and scales
     * {@code Darken}, {@code GreyLift}, {@code Haze} and {@code EdgeMix} down together by one factor when the
     * colour-stage mean would leave 0.08 to 0.85. Only fields a module wrote change. {@code InternalAlpha} is never
     * capped (eyes closed is exempt). During phases 1 to 4 it changes nothing.
     */
    public static void apply(EffectFrame f, UniformTarget t) {
        if (!capsApply(f)) {
            return;
        }
        capMax(t, UberLayout.Composite.GEO_ALPHA, GEO_ALPHA_CAP);
        capMax(t, UberLayout.Composite.RECURSION_DISC, RECURSION_DISC_CAP);
        capMax(t, UberLayout.Composite.EDGE_MIX, EDGE_MIX_CAP);
        capMax(t, UberLayout.Composite.CENTRE_DARK, CENTRE_DARK_CAP);
        if (t.isWritten(C, UberLayout.Composite.SCENE_DIM) && t.get(C, UberLayout.Composite.SCENE_DIM) < SCENE_DIM_MIN) {
            t.set(C, UberLayout.Composite.SCENE_DIM, SCENE_DIM_MIN);
        }
        if (t.isWritten(C, UberLayout.Composite.WORLD_VIS) && t.get(C, UberLayout.Composite.WORLD_VIS) != 1f) {
            t.set(C, UberLayout.Composite.WORLD_VIS, 1f);
        }
        keepMeanInBand(t);
    }

    /** The visual-disconnection spin {@code degPerS}, limited to 3 degrees per second outside a breakthrough. */
    public static float spinRate(EffectFrame f, float degPerS) {
        if (!capsApply(f)) {
            return degPerS;
        }
        return Math.max(-SPIN_CAP_DEG, Math.min(SPIN_CAP_DEG, degPerS));
    }

    /**
     * Estimated mean luminance of the reference scene after the colour stage: darken, then the grey lift, then the
     * haze, then {@code mix(scene * SceneDim, edges, EdgeMix)}.
     */
    public static float colourStageMean(float darken, float greyLift, float haze, float edgeMix, float sceneDim) {
        float m = REF_MEAN * (1f - darken);
        m += greyLift * (GREY_TARGET - m);
        m += haze * (HAZE_TARGET - m);
        return (1f - edgeMix) * m * sceneDim + edgeMix * EDGE_MEAN;
    }

    private static void keepMeanInBand(UniformTarget t) {
        float darken = valueOr(t, UberLayout.Composite.DARKEN, 0f);
        float greyLift = valueOr(t, UberLayout.Composite.GREY_LIFT, 0f);
        float haze = valueOr(t, UberLayout.Composite.HAZE, 0f);
        float edgeMix = valueOr(t, UberLayout.Composite.EDGE_MIX, 0f);
        float sceneDim = valueOr(t, UberLayout.Composite.SCENE_DIM, 1f);
        if (inBand(colourStageMean(darken, greyLift, haze, edgeMix, sceneDim))) {
            return;
        }
        // At scale 0 the mean is the reference mean, inside the band. Find the largest scale that stays inside.
        float lo = 0f;
        float hi = 1f;
        for (int step = 0; step < SEARCH_STEPS; step++) {
            float s = (lo + hi) * 0.5f;
            if (inBand(colourStageMean(darken * s, greyLift * s, haze * s, edgeMix * s, sceneDim))) {
                lo = s;
            } else {
                hi = s;
            }
        }
        scale(t, UberLayout.Composite.DARKEN, darken, lo);
        scale(t, UberLayout.Composite.GREY_LIFT, greyLift, lo);
        scale(t, UberLayout.Composite.HAZE, haze, lo);
        scale(t, UberLayout.Composite.EDGE_MIX, edgeMix, lo);
    }

    private static boolean inBand(float mean) {
        return mean >= MEAN_MIN && mean <= MEAN_MAX;
    }

    private static float valueOr(UniformTarget t, int offset, float unwritten) {
        return t.isWritten(C, offset) ? t.get(C, offset) : unwritten;
    }

    private static void scale(UniformTarget t, int offset, float value, float s) {
        if (t.isWritten(C, offset)) {
            t.set(C, offset, value * s);
        }
    }

    private static void capMax(UniformTarget t, int offset, float cap) {
        if (t.isWritten(C, offset) && t.get(C, offset) > cap) {
            t.set(C, offset, cap);
        }
    }
}
