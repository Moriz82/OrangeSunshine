package moriz.orangesunshine.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.test.PlaytestDrugs.Tier;

/** The playtest tiers keep their old {@code /drug set} levels, and each level maps back to its tier (ruling P3-R56). */
class PlaytestDrugsTest {
    @Test
    void tierLevelsAreTheUnitsOverTheHeavyUnits() {
        assertEquals(0.1, Tier.LIGHT.value);
        assertEquals(0.3, Tier.COMMON.value);
        assertEquals(1.0, Tier.HEAVY.value);
        for (Tier tier : Tier.values()) {
            assertEquals(tier.potency.units() / PotencyTier.HEAVY.units(), tier.value, 1e-6, tier.label());
            assertEquals(tier.potency, PotencyTier.nearest((float) tier.value * PotencyTier.HEAVY.units()), tier.label());
        }
    }
}
