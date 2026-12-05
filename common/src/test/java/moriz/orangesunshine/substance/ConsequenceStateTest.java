package moriz.orangesunshine.substance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.substance.ConsequenceState.Channel;
import moriz.orangesunshine.test.AllocationProbe;
import net.minecraft.nbt.CompoundTag;

/** The per-player consequence contributions: timed and held channels, the sink and the saved form. */
class ConsequenceStateTest {
    @Test
    void timedChannelEndsAfterItsTicks() {
        ConsequenceState state = new ConsequenceState();
        state.start(Channel.SEIZURE, 1f, 3);
        state.tick();
        state.tick();
        assertEquals(1f, state.value(Channel.SEIZURE));
        assertFalse(state.endedThisTick(Channel.SEIZURE));
        state.tick();
        assertEquals(0f, state.value(Channel.SEIZURE));
        assertTrue(state.endedThisTick(Channel.SEIZURE));
        state.tick();
        assertFalse(state.endedThisTick(Channel.SEIZURE));
        assertFalse(state.hasEffects());
    }

    @Test
    void heldChannelStaysUntilChanged() {
        ConsequenceState state = new ConsequenceState();
        assertTrue(state.hold(Channel.INTERACTION_NAUSEA, 0.5f));
        assertFalse(state.hold(Channel.INTERACTION_NAUSEA, 0.5f), "same value is no change");
        for (int i = 0; i < 1000; i++) {
            state.tick();
        }
        assertEquals(0.5f, state.value(Channel.INTERACTION_NAUSEA));
        assertTrue(state.hold(Channel.INTERACTION_NAUSEA, 0f));
        assertFalse(state.hasEffects());
    }

    @Test
    void writeAddsEachChannelToItsEffect() {
        ConsequenceState state = new ConsequenceState();
        state.hold(Channel.INTERACTION_NAUSEA, 0.25f);
        state.start(Channel.WITHDRAWAL_NAUSEA, 0.6f, 600);
        state.start(Channel.WITHDRAWAL_ANXIETY, 0.6f, 600);
        state.start(Channel.BLACKOUT, 1f, 60);
        state.start(Channel.CRAVING, 1f, 600);
        MutableEffectIntensities sink = new MutableEffectIntensities();
        state.write(sink);
        assertEquals(0.7f, sink.get(Effects.NAUSEA), 1e-6, "1 - (1 - 0.25)(1 - 0.6)");
        assertEquals(0.6f, sink.get(Effects.INCREASED_HEART_RATE), 1e-6, "cognitive/anxiety is an alias of increased heart rate");
        assertEquals(1f, sink.get(Effects.MEMORY_SUPPRESSION), 1e-6, "cognitive/cognitive_disconnection is an alias of memory suppression");
        assertEquals(0f, sink.get(Effects.SEIZURE));
        assertTrue(state.isActive(Channel.CRAVING), "craving is a HUD flag");
    }

    @Test
    void savedFormRoundTrips() {
        ConsequenceState state = new ConsequenceState();
        state.hold(Channel.RESPIRATORY, 1f);
        state.start(Channel.SEIZURE, 1f, 40);
        state.recordSmoked(12f, 5L);
        CompoundTag tag = new CompoundTag();
        state.toNbt(tag);
        ConsequenceState loaded = new ConsequenceState();
        loaded.fromNbt(tag);
        assertEquals(1f, loaded.value(Channel.RESPIRATORY));
        assertEquals(1f, loaded.value(Channel.SEIZURE));
        for (int i = 0; i < 40; i++) {
            loaded.tick();
        }
        assertEquals(0f, loaded.value(Channel.SEIZURE), "the remaining ticks are saved");
        assertEquals(12f, loaded.smokedUnits(5L), 1e-6);
    }

    /** FS judgment call 20: the smoked units of the last three Minecraft days count. */
    @Test
    void smokedUnitsCoverTheLastThreeDays() {
        ConsequenceState state = new ConsequenceState();
        state.recordSmoked(10f, 0L);
        state.recordSmoked(5f, 24_000L);
        state.recordSmoked(3f, 48_000L);
        assertEquals(18f, state.smokedUnits(48_000L), 1e-6);
        assertEquals(8f, state.smokedUnits(72_000L), 1e-6, "the first day has left the window");
        assertEquals(0f, state.smokedUnits(200_000L), 1e-6);
    }

    @Tag("alloc")
    @Test
    void writeAndTickDoNotAllocate() {
        ConsequenceState state = new ConsequenceState();
        state.hold(Channel.INTERACTION_NAUSEA, 0.25f);
        state.hold(Channel.INTERACTION_ANXIETY, 0.25f);
        MutableEffectIntensities sink = new MutableEffectIntensities();
        AllocationProbe.assertNoAllocation("consequence write and tick", () -> {
            if (!state.isActive(Channel.SEIZURE)) {
                state.start(Channel.SEIZURE, 1f, 50);
            }
            state.tick();
            sink.clear();
            state.hasEffects();
            state.write(sink);
        }, 20_000, 100_000);
    }
}
