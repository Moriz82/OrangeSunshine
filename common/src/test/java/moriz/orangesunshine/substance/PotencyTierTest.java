package moriz.orangesunshine.substance;

import static moriz.orangesunshine.substance.PotencyTier.COMMON;
import static moriz.orangesunshine.substance.PotencyTier.HEAVY;
import static moriz.orangesunshine.substance.PotencyTier.LIGHT;
import static moriz.orangesunshine.substance.PotencyTier.STRONG;
import static moriz.orangesunshine.substance.PotencyTier.THRESHOLD;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;

/** FS 3.1: tier units, accumulated bands and tooltip keys. */
class PotencyTierTest {
    @Test
    void tierBandsMatchFeatureSpec() {
        assertEquals(Optional.empty(), PotencyTier.ofUnits(0.4f));
        assertEquals(LIGHT, PotencyTier.ofUnits(1f).orElseThrow());
        assertEquals(COMMON, PotencyTier.ofUnits(3f).orElseThrow());
        assertEquals(HEAVY, PotencyTier.ofUnits(10f).orElseThrow());
    }

    @Test
    void bandEdgesAreLowerInclusive() {
        assertEquals(THRESHOLD, PotencyTier.ofUnits(0.5f).orElseThrow());
        assertEquals(THRESHOLD, PotencyTier.ofUnits(0.99f).orElseThrow());
        assertEquals(LIGHT, PotencyTier.ofUnits(2.99f).orElseThrow());
        assertEquals(COMMON, PotencyTier.ofUnits(5.99f).orElseThrow());
        assertEquals(STRONG, PotencyTier.ofUnits(6f).orElseThrow());
        assertEquals(STRONG, PotencyTier.ofUnits(9.99f).orElseThrow());
        assertEquals(HEAVY, PotencyTier.ofUnits(30f).orElseThrow());
        assertEquals(Optional.empty(), PotencyTier.ofUnits(0f));
        assertEquals(Optional.empty(), PotencyTier.ofUnits(-1f));
        assertEquals(Optional.empty(), PotencyTier.ofUnits(Float.NaN));
    }

    @Test
    void unitsPerDoseMatchFeatureSpec() {
        assertEquals(0.5f, THRESHOLD.units());
        assertEquals(1f, LIGHT.units());
        assertEquals(3f, COMMON.units());
        assertEquals(6f, STRONG.units());
        assertEquals(10f, HEAVY.units());
    }

    /**
     * Ruling P3-R56: {@code /drug set} on a substance doses the tier whose units are nearest; a tie
     * goes to the lower tier.
     */
    @Test
    void nearestTierByUnitsTiesGoToTheLowerTier() {
        assertEquals(THRESHOLD, PotencyTier.nearest(0.1f));
        assertEquals(THRESHOLD, PotencyTier.nearest(0.5f));
        assertEquals(THRESHOLD, PotencyTier.nearest(0.75f));
        assertEquals(LIGHT, PotencyTier.nearest(0.76f));
        assertEquals(LIGHT, PotencyTier.nearest(2f));
        assertEquals(COMMON, PotencyTier.nearest(2.5f));
        assertEquals(COMMON, PotencyTier.nearest(4.5f));
        assertEquals(STRONG, PotencyTier.nearest(5f));
        assertEquals(STRONG, PotencyTier.nearest(8f));
        assertEquals(HEAVY, PotencyTier.nearest(8.01f));
        assertEquals(HEAVY, PotencyTier.nearest(30f));
        // The /drug set value 0 to 1 times the heavy units, as float arithmetic gives it.
        assertEquals(LIGHT, PotencyTier.nearest((float) 0.2 * HEAVY.units()));
        assertEquals(STRONG, PotencyTier.nearest((float) 0.5 * HEAVY.units()));
        assertEquals(COMMON, PotencyTier.nearest((float) 0.3 * HEAVY.units()));
    }

    @Test
    void tooltipKeyAndCodecUseLowerCaseNames() {
        assertEquals("tooltip.orangesunshine.potency.threshold", THRESHOLD.tooltipKey());
        assertEquals("tooltip.orangesunshine.potency.heavy", HEAVY.tooltipKey());
        assertEquals(STRONG, PotencyTier.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("strong")).getOrThrow());
        assertEquals(new JsonPrimitive("common"), PotencyTier.CODEC.encodeStart(JsonOps.INSTANCE, COMMON).getOrThrow());
    }
}
