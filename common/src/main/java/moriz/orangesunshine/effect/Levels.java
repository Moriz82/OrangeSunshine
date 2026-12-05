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
}
