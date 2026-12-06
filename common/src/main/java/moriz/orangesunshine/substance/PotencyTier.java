package moriz.orangesunshine.substance;

import java.util.Locale;
import java.util.Optional;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/**
 * Dose tiers of FS 3.1. A dose of a tier adds {@link #units()} to the accumulated units of its
 * substance. The accumulated band of each tier starts at its units and ends below the next tier.
 */
public enum PotencyTier implements StringRepresentable {
    THRESHOLD(0.5f),
    LIGHT(1f),
    COMMON(3f),
    STRONG(6f),
    HEAVY(10f);

    public static final Codec<PotencyTier> CODEC = StringRepresentable.fromEnum(PotencyTier::values);

    private static final PotencyTier[] VALUES = values();
    /** One instance per tier, so {@link #ofUnits} does not allocate. */
    private static final Optional<PotencyTier>[] PRESENT = present();

    private final float units;
    private final String name;

    PotencyTier(float units) {
        this.units = units;
        this.name = name().toLowerCase(Locale.ROOT);
    }

    @SuppressWarnings("unchecked")
    private static Optional<PotencyTier>[] present() {
        Optional<PotencyTier>[] present = new Optional[VALUES.length];
        for (PotencyTier tier : VALUES) {
            present[tier.ordinal()] = Optional.of(tier);
        }
        return present;
    }

    /** Units per dose of this tier. */
    public float units() {
        return units;
    }

    /** The tier whose band contains {@code effectiveUnits}. Empty below the threshold band and for NaN. */
    public static Optional<PotencyTier> ofUnits(float effectiveUnits) {
        for (int i = VALUES.length - 1; i >= 0; i--) {
            if (effectiveUnits >= VALUES[i].units) {
                return PRESENT[i];
            }
        }
        return Optional.empty();
    }

    /**
     * The tier whose units per dose are nearest to {@code units}; a tie goes to the lower tier
     * (ruling P3-R56, {@code /drug set} on a substance). Below the threshold units it is the
     * threshold, above the heavy units it is heavy.
     */
    public static PotencyTier nearest(float units) {
        PotencyTier best = VALUES[0];
        for (int i = 1; i < VALUES.length; i++) {
            // Float arithmetic: a value a rounding error from the midpoint is a tie.
            if (Math.abs(units - VALUES[i].units) < Math.abs(units - best.units) - 1e-4f) {
                best = VALUES[i];
            }
        }
        return best;
    }

    /** The lang key of the tier word, the argument of the tooltip line {@code Potency: <tier>} ({@link PotencyTooltip#POTENCY}). */
    public String tooltipKey() {
        return "tooltip.orangesunshine.potency." + name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
