package moriz.orangesunshine.substance;

import static moriz.orangesunshine.substance.PotencyTier.COMMON;
import static moriz.orangesunshine.substance.PotencyTier.HEAVY;
import static moriz.orangesunshine.substance.PotencyTier.STRONG;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import moriz.orangesunshine.config.SubstanceConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

/** FS judgment call 25 and R24: who can have a seizure, when, and how often. */
class SeizureTriggerTest {
    private static Substance flakka() {
        return TestSubstances.file("flakka");
    }

    private static Substance lsd() {
        return TestSubstances.file("lsd");
    }

    private static SubstanceConfig cfg() {
        return new SubstanceConfig();
    }

    @Test
    void seizureOnlyForListedSubstancesAtHeavy() {
        assertTrue(SeizureTrigger.shouldTrigger(flakka(), HEAVY, false, 9999, 0f, cfg()));
        assertFalse(SeizureTrigger.shouldTrigger(flakka(), COMMON, false, 9999, 0f, cfg()));
        assertFalse(SeizureTrigger.shouldTrigger(lsd(), HEAVY, false, 9999, 0f, cfg()));
    }

    @Test
    void seizureRespectsCooldown() {
        assertFalse(SeizureTrigger.shouldTrigger(flakka(), HEAVY, false, 100, 0f, cfg()));
        assertTrue(SeizureTrigger.shouldTrigger(flakka(), HEAVY, false, cfg().seizure.cooldownTicks, 0f, cfg()));
    }

    @Test
    void crossedOverdoseLineTriggersBelowHeavy() {
        assertTrue(SeizureTrigger.shouldTrigger(flakka(), STRONG, true, 9999, 0f, cfg()));
    }

    @Test
    void rollMustBeBelowTheChance() {
        assertTrue(SeizureTrigger.shouldTrigger(flakka(), HEAVY, false, 9999, 0.039f, cfg()));
        assertFalse(SeizureTrigger.shouldTrigger(flakka(), HEAVY, false, 9999, 0.04f, cfg()));
    }

    /** The seven FS 4.9 seizure substances can trigger. Classic psychedelics never do (R24), even past any line. */
    @Test
    void listedSubstancesOnly() {
        for (String name : List.of("25b_nbome", "methamphetamine", "flakka", "mdma", "mda", "pma", "atropine")) {
            assertTrue(SeizureTrigger.shouldTrigger(TestSubstances.file(name), HEAVY, false, 9999, 0f, cfg()), name);
        }
        for (String name : List.of("lsd", "ald52", "psilocybin", "mescaline", "lsa", "dmt", "5_meo_dmt", "two_cb", "diazepam")) {
            assertFalse(SeizureTrigger.shouldTrigger(TestSubstances.file(name), HEAVY, true, 9999, 0f, cfg()), name);
        }
    }

    /**
     * The brief's "roll once per second": with two seizure substances at heavy, one roll decides,
     * so a second substance does not double the chance.
     */
    @Test
    void twoSeizureSubstancesRollOnce() {
        SubstanceIndex index = TestSubstances.files("flakka", "methamphetamine");
        SubstanceState state = TestSubstances.sober(index);
        TestSubstances.dose(state, index, "flakka", HEAVY, Phase.PEAK, 0);
        TestSubstances.dose(state, index, "methamphetamine", HEAVY, Phase.PEAK, 0);
        int[] draws = new int[1];
        RandomSource random = new LegacyRandomSource(0) {
            @Override
            public float nextFloat() {
                draws[0]++;
                return 0.99f;
            }
        };
        assertFalse(SeizureTrigger.roll(state, index, 9999, random, cfg()));
        assertEquals(1, draws[0], "random draws for two eligible substances");
    }

    @Test
    void noRollWithoutAnEligibleSubstance() {
        SubstanceIndex index = TestSubstances.files("flakka", "lsd");
        SubstanceState state = TestSubstances.sober(index);
        TestSubstances.dose(state, index, "flakka", COMMON, Phase.PEAK, 0);
        TestSubstances.dose(state, index, "lsd", HEAVY, Phase.PEAK, 0);
        assertFalse(SeizureTrigger.roll(state, index, 9999, RandomSource.create(0), cfg()));
        state = TestSubstances.sober(index);
        TestSubstances.dose(state, index, "flakka", HEAVY, Phase.PEAK, 0);
        SubstanceConfig always = cfg();
        always.seizure.chancePerSecond = 1f;
        assertTrue(SeizureTrigger.roll(state, index, 9999, RandomSource.create(0), always));
    }
}
