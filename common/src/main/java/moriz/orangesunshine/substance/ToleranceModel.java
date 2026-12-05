package moriz.orangesunshine.substance;

/**
 * The tolerance arithmetic of FS 3.3 and 4.4. Pure and allocation-free.
 *
 * <ul>
 *   <li>A dose adds {@code gain x units / 3}. A negative gain is reverse tolerance (kava).</li>
 *   <li>Tolerance halves every half-life.</li>
 *   <li>Every value stays in {@link SubstanceState#MIN_TOLERANCE} to {@link SubstanceState#MAX_TOLERANCE}.</li>
 *   <li>Cross-tolerance: a dose also adds half its gain to the other members of its tolerance group
 *       and to every substance whose {@code receivesFrom} names that group.</li>
 * </ul>
 */
public final class ToleranceModel {
    private ToleranceModel() {
    }

    /** The tolerance after a dose of {@code units} with {@code gain}, clamped (FS 3.3). */
    public static float afterDose(float tolerance, float gain, float units) {
        return clamp(tolerance + gain * units / PotencyTier.COMMON.units());
    }

    /** The tolerance after {@code ticks} of decay with a half-life of {@code halfLifeTicks}. A half-life of 0 or less keeps the value. */
    public static float decay(float tolerance, float halfLifeTicks, int ticks) {
        return decay(tolerance, (double) halfLifeTicks, (long) ticks);
    }

    /** {@link #decay(float, float, int)} for long spans, such as a player who was offline. */
    public static float decay(float tolerance, double halfLifeTicks, long ticks) {
        if (tolerance == 0f || ticks <= 0 || !(halfLifeTicks > 0)) {
            return tolerance;
        }
        return clamp((float) (tolerance * Math.pow(0.5, ticks / halfLifeTicks)));
    }

    /**
     * Applies a finished dose of {@code units} of substance {@code s} to {@code tolerance}, indexed
     * like {@code index}: its own gain, and half the gain for its cross-tolerance group (FS 4.4).
     */
    public static void applyCompletedDose(float[] tolerance, SubstanceIndex index, int s, float units) {
        ToleranceSpec spec = index.get(s).tolerance();
        tolerance[s] = afterDose(tolerance[s], spec.gain(), units);
        String group = spec.group().orElse(null);
        if (group == null) {
            return;
        }
        float half = spec.gain() / 2f;
        for (int other = 0; other < index.size(); other++) {
            if (other == s) {
                continue;
            }
            ToleranceSpec receiver = index.get(other).tolerance();
            if (group.equals(receiver.group().orElse(null)) || receiver.receivesFrom().contains(group)) {
                tolerance[other] = afterDose(tolerance[other], half, units);
            }
        }
    }

    private static float clamp(float value) {
        if (Float.isNaN(value)) {
            return 0f;
        }
        return Math.max(SubstanceState.MIN_TOLERANCE, Math.min(SubstanceState.MAX_TOLERANCE, value));
    }
}
