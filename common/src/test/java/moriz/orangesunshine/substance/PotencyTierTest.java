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

    @Test
    void tooltipKeyAndCodecUseLowerCaseNames() {
        assertEquals("tooltip.orangesunshine.potency.threshold", THRESHOLD.tooltipKey());
        assertEquals("tooltip.orangesunshine.potency.heavy", HEAVY.tooltipKey());
        assertEquals(STRONG, PotencyTier.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("strong")).getOrThrow());
        assertEquals(new JsonPrimitive("common"), PotencyTier.CODEC.encodeStart(JsonOps.INSTANCE, COMMON).getOrThrow());
    }
}
