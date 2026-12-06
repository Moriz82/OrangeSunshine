package moriz.orangesunshine.client.effect;

import static moriz.orangesunshine.substance.TestSubstances.dose;
import static moriz.orangesunshine.substance.TestSubstances.effect;
import static moriz.orangesunshine.substance.TestSubstances.sober;
import static moriz.orangesunshine.substance.TestSubstances.substance;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.TestSubstances;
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

    private static final SubstanceIndex BREAKTHROUGH_INDEX = SubstanceIndex.of(List.of(TestSubstances.dmtLike()));

    @AfterEach
    void resetServerDefinitions() {
        SubstanceManager.resetClient();
    }

    private static SubstanceState heavyBreakthrough() {
        SubstanceState state = sober(BREAKTHROUGH_INDEX);
        dose(state, BREAKTHROUGH_INDEX, "dmt_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        return state;
    }

    /** FS 13: the client evaluates with the server's breakthrough switch, not a literal. */
    @Test
    void localWriteFollowsServerBreakthroughSwitch() {
        SubstanceClientSource.tick(null);
        SubstanceState state = heavyBreakthrough();
        SubstanceManager.acceptFromServer(List.of(), 1f, 0, false);
        MutableEffectIntensities off = new MutableEffectIntensities();
        SubstanceClientSource.INSTANCE.writeLocal(state, BREAKTHROUGH_INDEX, 0f, off);
        assertEquals(0f, off.get(Effects.BREAKTHROUGH));
        assertEquals(-1, off.breakthroughStyle());
        assertEquals(1f, off.get(Effects.TRACERS), "the substance is at its heavy peak");

        SubstanceManager.acceptFromServer(List.of(), 1f, 0, true);
        MutableEffectIntensities on = new MutableEffectIntensities();
        SubstanceClientSource.INSTANCE.writeLocal(state, BREAKTHROUGH_INDEX, 0f, on);
        assertEquals(1f, on.get(Effects.BREAKTHROUGH));
    }

    /** The remote-player path of {@code write} evaluates through the same switch. */
    @Test
    void remoteEvaluationFollowsServerBreakthroughSwitch() {
        SubstanceState state = heavyBreakthrough();
        SubstanceManager.acceptFromServer(List.of(), 1f, 0, false);
        MutableEffectIntensities off = new MutableEffectIntensities();
        SubstanceClientSource.evaluateSubstances(state, BREAKTHROUGH_INDEX, 0f, off);
        assertEquals(0f, off.get(Effects.BREAKTHROUGH));
        assertEquals(1f, off.get(Effects.TRACERS));

        SubstanceManager.acceptFromServer(List.of(), 1f, 0, true);
        MutableEffectIntensities on = new MutableEffectIntensities();
        SubstanceClientSource.evaluateSubstances(state, BREAKTHROUGH_INDEX, 0f, on);
        assertEquals(1f, on.get(Effects.BREAKTHROUGH));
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
