package moriz.orangesunshine.client.clienttest;

/**
 * World-visibility thresholds of {@link ImageMetrics#structureCorrelation} against the sober {@code DAY} baseline
 * ({@code docs/effect-library.md} section 4.4). Both start at the provisional library values. The controller sets
 * {@link #T_VIS} from {@link StructureCalibration} after Task 15b, and Task 15b sets {@link #T_HIDE}.
 */
public final class Thresholds {
    /** A non-breakthrough heavy shot keeps the world visible at or above this. Provisional. */
    public static final float T_VIS = 0.40f;
    /** A breakthrough IMMERSED shot hides the world at or below this. Provisional. */
    public static final float T_HIDE = 0.15f;

    private Thresholds() {
    }
}
