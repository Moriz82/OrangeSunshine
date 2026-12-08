package moriz.orangesunshine.effect;

/** Maps an intensity to the wiki level bands of an effect. */
public final class Levels {
    private Levels() {
    }

    /** Level {@code ceil(i * levels)} for {@code i > 0} (equal bands), 0 for {@code i <= 0}. */
    public static int level(float i, int levels) {
        if (!(i > 0f)) {
            return 0;
        }
        if (i >= 1f) {
            return levels;
        }
        return Math.min(levels, (int) Math.ceil(i * levels));
    }

    /** The intensity over which a level row blends from the previous level at the start of each band. */
    public static final float LEVEL_BLEND = 0.05f;

    /**
     * A level row of library section 4.1 (ruling P4-R13): {@code values[L - 1]} inside band {@code L} of
     * {@code L = ceil(i N)}, blended linearly from the previous level's value (0 before level 1) over the first
     * {@link #LEVEL_BLEND} of intensity of each band, so no band edge shows a step. 0 for {@code i <= 0}.
     */
    public static float levelRow(float i, float[] values) {
        int n = values.length;
        int level = level(i, n);
        if (level == 0) {
            return 0f;
        }
        float from = level == 1 ? 0f : values[level - 2];
        float t = Math.min(1f, (Math.min(i, 1f) - (float) (level - 1) / n) / LEVEL_BLEND);
        return from + (values[level - 1] - from) * Math.max(0f, t);
    }

    /**
     * Linear between the band-end points {@code (k / n, bandEndValues[k - 1])}, starting at {@code (0, 0)}.
     * The input clamps to 0 to 1.
     */
    public static float piecewise(float i, float[] bandEndValues) {
        int n = bandEndValues.length;
        if (!(i > 0f)) {
            return 0f;
        }
        if (i >= 1f) {
            return bandEndValues[n - 1];
        }
        float x = i * n;
        int band = (int) x;
        float from = band == 0 ? 0f : bandEndValues[band - 1];
        return from + (bandEndValues[band] - from) * (x - band);
    }

    /**
     * Library section 4.1 starting value at intensity {@code i} from the values at 0.25, 0.5 and 1.0. Linear between
     * the points and constant above 1. Below 0.25 an amount falls linearly to 0 at {@code i = 0}, and a shape (size,
     * period, angle, threshold) holds {@code v25}.
     */
    public static float tune(float i, float v25, float v50, float v100, boolean amount) {
        if (!(i > 0f)) {
            return amount ? 0f : v25;
        }
        if (i < 0.25f) {
            return amount ? v25 * (i * 4f) : v25;
        }
        if (i < 0.5f) {
            return v25 + (v50 - v25) * ((i - 0.25f) * 4f);
        }
        if (i < 1f) {
            return v50 + (v100 - v50) * ((i - 0.5f) * 2f);
        }
        return v100;
    }

    /**
     * Target size level of a world-anchored size (library section 1, size changes): 0 up to {@code i = 0.25}, 1 at
     * 0.5 and 2 at 1.0, linear between. {@code SizeLevels} rate-limits the result.
     */
    public static float sizeLevel(float i) {
        if (!(i > 0.25f)) {
            return 0f;
        }
        if (i < 0.5f) {
            return (i - 0.25f) * 4f;
        }
        if (i < 1f) {
            return 1f + (i - 0.5f) * 2f;
        }
        return 2f;
    }
}
