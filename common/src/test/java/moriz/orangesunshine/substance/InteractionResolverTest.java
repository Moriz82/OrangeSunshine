package moriz.orangesunshine.substance;

import static moriz.orangesunshine.substance.RiskLevel.CAUTION;
import static moriz.orangesunshine.substance.RiskLevel.DANGEROUS;
import static moriz.orangesunshine.substance.RiskLevel.UNSAFE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** FS 4.5: the risk of a pair is the higher level that either side lists for the other. */
class InteractionResolverTest {
    private static Substance alcohol() {
        return TestSubstances.file("alcohol");
    }

    private static Substance morphine() {
        return TestSubstances.file("morphine");
    }

    private static Substance nicotine() {
        return TestSubstances.file("nicotine");
    }

    private static Substance cocaine() {
        return TestSubstances.file("cocaine");
    }

    @Test
    void alcoholAndOpioidAreDangerous() {
        assertEquals(DANGEROUS, InteractionResolver.risk(alcohol(), morphine()).orElseThrow());
    }

    @Test
    void nicotineHasNoInteractions() {
        assertTrue(InteractionResolver.risk(nicotine(), cocaine()).isEmpty());
    }

    @Test
    void featureSpecRows() {
        assertEquals(DANGEROUS, InteractionResolver.risk(TestSubstances.file("heroin"), cocaine()).orElseThrow(), "opioids x cocaine");
        assertEquals(CAUTION, InteractionResolver.risk(alcohol(), TestSubstances.file("cannabis")).orElseThrow(), "alcohol x cannabis");
        assertEquals(DANGEROUS, InteractionResolver.risk(TestSubstances.file("ayahuasca"), TestSubstances.file("mdma")).orElseThrow(), "MAOI x mdma");
        assertEquals(UNSAFE, InteractionResolver.risk(TestSubstances.file("lsd"), TestSubstances.file("atropine")).orElseThrow(), "lsd x atropine");
    }

    @Test
    void bothOrdersGiveTheSameLevel() {
        assertEquals(InteractionResolver.risk(alcohol(), morphine()), InteractionResolver.risk(morphine(), alcohol()));
    }

    /** One side lists the other's id at caution, the other lists the first one's group as dangerous. */
    @Test
    void higherLevelWins() {
        Substance a = TestSubstances.substance("a", "\"groups\": [\"stimulant\"], \"interactions\": [{\"with\": \"b\", \"level\": \"caution\"}],", "");
        Substance b = TestSubstances.substance("b", "\"interactions\": [{\"with\": \"#stimulant\", \"level\": \"dangerous\"}],", "");
        assertEquals(DANGEROUS, InteractionResolver.risk(a, b).orElseThrow());
        assertEquals(DANGEROUS, InteractionResolver.risk(b, a).orElseThrow());
    }

    @Test
    void namespacedIdMatches() {
        Substance a = TestSubstances.substance("a", "\"interactions\": [{\"with\": \"orangesunshine:b\", \"level\": \"unsafe\"}],", "");
        Substance b = TestSubstances.substance("b", "", "");
        Substance other = TestSubstances.substance("ab", "", "");
        assertEquals(UNSAFE, InteractionResolver.risk(a, b).orElseThrow());
        assertTrue(InteractionResolver.risk(a, other).isEmpty());
    }

    /** Cocaine lists {@code #stimulant} and is a stimulant, but a substance never pairs with itself. */
    @Test
    void substanceNeverPairsWithItself() {
        assertTrue(InteractionResolver.risk(cocaine(), cocaine()).isEmpty());
    }
}
