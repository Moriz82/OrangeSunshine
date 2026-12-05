package moriz.orangesunshine.client.effect;

import static moriz.orangesunshine.substance.TestSubstances.dose;
import static moriz.orangesunshine.substance.TestSubstances.effect;
import static moriz.orangesunshine.substance.TestSubstances.sober;
import static moriz.orangesunshine.substance.TestSubstances.substance;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.test.AllocationProbe;

/** The local-player path of {@link SubstanceClientSource}. A player needs a client, so these tests use no player. */
class SubstanceClientSourceTest {
    private static final SubstanceIndex INDEX = SubstanceIndex.of(List.of(
            substance("lsd", "\"tint\": 1122867,", String.join(",",
                    effect("visual/visual_drifting", "light", 1f),
                    effect("visual/colour_tinting", "threshold", 0.5f)))));

    @Test
    void soberLocalPlayerIsInactive() {
        SubstanceClientSource.tick(null);
        SubstanceClientSource.tick(null);
        assertFalse(SubstanceClientSource.INSTANCE.isActiveLocal(sober(INDEX)));
        MutableEffectIntensities sink = new MutableEffectIntensities();
        SubstanceClientSource.INSTANCE.writeLocal(sober(INDEX), INDEX, 0.5f, sink);
        assertTrue(sink.isEmpty());
    }

    @Test
    void localWriteEvaluatesTheSyncedState() {
        SubstanceClientSource.tick(null);
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.HEAVY, Phase.PEAK, 0);
        assertTrue(SubstanceClientSource.INSTANCE.isActiveLocal(state));
        MutableEffectIntensities sink = new MutableEffectIntensities();
        SubstanceClientSource.INSTANCE.writeLocal(state, INDEX, 0.5f, sink);
        assertEquals(1f, sink.get(Effects.VISUAL_DRIFTING));
        assertEquals(0x112233, sink.tintRgb());
    }

    @Tag("alloc")
    @Test
    void localWriteDoesNotAllocate() {
        SubstanceClientSource.tick(null);
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.STRONG, Phase.COMEUP, 40);
        MutableEffectIntensities sink = new MutableEffectIntensities();
        AllocationProbe.assertNoAllocation("substance client write", () -> {
            sink.clear();
            SubstanceClientSource.INSTANCE.isActiveLocal(state);
            SubstanceClientSource.INSTANCE.writeLocal(state, INDEX, 0.5f, sink);
        }, 20_000, 100_000);
    }
}
