package moriz.orangesunshine.substance;

import static moriz.orangesunshine.substance.PotencyTier.COMMON;
import static moriz.orangesunshine.substance.PotencyTier.HEAVY;
import static moriz.orangesunshine.substance.PotencyTier.LIGHT;
import static moriz.orangesunshine.substance.PotencyTier.STRONG;
import static moriz.orangesunshine.substance.PotencyTier.THRESHOLD;
import static moriz.orangesunshine.substance.Route.ORAL;
import static moriz.orangesunshine.substance.Route.SMOKED;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.test.AllocationProbe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

/** Doses, phases, tolerance and saved state of {@link SubstanceState} (Plan 3 Task 3, FS 3.1 and 3.4). */
class SubstanceStateTest {
    private static final SubstanceConfig CONFIG = new SubstanceConfig();
    /** Cannabis smoked (FS 4.3) in ticks at time scale 1: onset, come-up, peak, offset, after. */
    private static final int[] SMOKED_TICKS = new Timeline(5, 7.5f, 30, 210, 112.5f).toTicks(1f, 1200);
    /** Cannabis half-life (FS 4.1) in ticks: 10.5 Minecraft days. */
    private static final long HALF_LIFE_TICKS = 252_000L;

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("orangesunshine", path);
    }

    /** Cannabis with its smoked and oral timelines and tolerance (FS 4.1, 4.3), and no sources or effects. */
    private static Substance substance(String path, String aliases) {
        String json = """
                {"aliases": %s,
                 "routes": [
                   {"route": "smoked", "timeline": {"onset": 5, "comeup": 7.5, "peak": 30, "offset": 210, "after": 112.5}},
                   {"route": "oral", "timeline": {"onset": 40, "comeup": 45, "peak": 90, "offset": 300, "after": 540}}],
                 "tolerance": {"half_life_days": 10.5, "baseline_days": 17.5, "gain": 0.1}}
                """.formatted(aliases);
        return Substance.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow().withId(id(path));
    }

    private static final SubstanceIndex CANNABIS = SubstanceIndex.of(List.of(substance("cannabis", "[\"weed\"]")));

    private static SubstanceState stateWithCannabis() {
        SubstanceState state = new SubstanceState();
        state.resize(CANNABIS);
        return state;
    }

    /** Ticks until the substance leaves {@code phase}. Returns the ticks taken. */
    private static int tickThrough(SubstanceState state, Phase phase) {
        int ticks = 0;
        while (state.phase(0) == phase) {
            state.tick(CANNABIS, CONFIG);
            ticks++;
        }
        return ticks;
    }

    private static void tickInto(SubstanceState state, Phase phase) {
        while (state.phase(0) != phase) {
            state.tick(CANNABIS, CONFIG);
        }
    }

    @Test
    void threeRipsAreCommon() {
        var s = stateWithCannabis();
        for (int i = 0; i < 3; i++) {
            s.dose(0, SMOKED, LIGHT, 30);
        }
        assertEquals(COMMON, s.tier(0).orElseThrow());
    }

    @Test
    void oneRipIsLight() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, LIGHT, 30);
        assertEquals(LIGHT, s.tier(0).orElseThrow());
    }

    @Test
    void unitsAreCappedAtThreeHeavy() {
        var s = stateWithCannabis();
        for (int i = 0; i < 64; i++) {
            s.dose(0, SMOKED, HEAVY, 30);
        }
        assertEquals(30f, s.effectiveUnits(0));
        assertEquals(30f, SubstanceState.MAX_UNITS);
    }

    @Test
    void noDoseIsNoTier() {
        var s = stateWithCannabis();
        assertEquals(Optional.empty(), s.tier(0));
        assertEquals(Phase.NONE, s.phase(0));
        assertFalse(s.isActive());
    }

    /** Every phase lasts its FS 3.2 ticks, in order, and the end clears the units. */
    @Test
    void phasesAdvanceAndEnd() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, COMMON, 30);
        List<Phase> order = new ArrayList<>();
        List<Integer> lengths = new ArrayList<>();
        while (s.phase(0) != Phase.NONE) {
            Phase phase = s.phase(0);
            order.add(phase);
            lengths.add(tickThrough(s, phase));
        }
        assertEquals(List.of(Phase.ONSET, Phase.COMEUP, Phase.PEAK, Phase.OFFSET, Phase.AFTER), order);
        assertEquals(List.of(SMOKED_TICKS[0], SMOKED_TICKS[1], SMOKED_TICKS[2], SMOKED_TICKS[3], SMOKED_TICKS[4]), lengths);
        assertEquals(0f, s.effectiveUnits(0));
        assertEquals(Optional.empty(), s.tier(0));
        assertFalse(s.isActive(), "the end was reported, so nothing is left to tick");
    }

    /** The FS 3.1 timeline curve of substance 0 now. */
    private static float curve(SubstanceState state) {
        return Timeline.curve(state.phase(0), state.ticksInPhase(0), state.phaseTicks(0));
    }

    /**
     * Ruling P3-R16: a redose in the peak restarts the come-up at the progress whose curve value is
     * the value before the dose, so the effect never drops.
     */
    @Test
    void peakRedoseNeverLowersTheEffect() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, LIGHT, 30);
        tickInto(s, Phase.PEAK);
        s.tick(CANNABIS, CONFIG);
        float before = curve(s);
        s.dose(0, SMOKED, LIGHT, 30);
        assertEquals(Phase.COMEUP, s.phase(0));
        assertEquals(2f, s.effectiveUnits(0));
        assertTrue(curve(s) >= before, "curve right after the redose " + curve(s) + " >= before " + before);
        s.tick(CANNABIS, CONFIG);
        assertTrue(curve(s) >= before, "curve on the tick after the redose " + curve(s) + " >= before " + before);
    }

    /** Ruling P3-R16 in the offset, on the same route and on another route. */
    @Test
    void offsetRedoseNeverLowersTheEffect() {
        for (var route : List.of(SMOKED, ORAL)) {
            var s = stateWithCannabis();
            s.dose(0, SMOKED, LIGHT, 30);
            tickInto(s, Phase.OFFSET);
            for (int i = 0; i < SMOKED_TICKS[3] / 2; i++) {
                s.tick(CANNABIS, CONFIG);
            }
            float before = curve(s);
            assertTrue(before > 0f && before < 1f, "half-way through the offset: " + before);
            s.dose(0, route, COMMON, 30);
            assertEquals(Phase.COMEUP, s.phase(0), route + " phase after the redose");
            assertTrue(curve(s) >= before, route + ": curve right after the redose " + curve(s) + " >= before " + before);
            s.tick(CANNABIS, CONFIG);
            assertTrue(curve(s) >= before, route + ": curve on the tick after the redose " + curve(s) + " >= before " + before);
        }
    }

    @Test
    void offsetRedoseRestartsComeup() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, LIGHT, 30);
        tickInto(s, Phase.OFFSET);
        s.dose(0, ORAL, COMMON, 30);
        assertEquals(Phase.COMEUP, s.phase(0));
        assertEquals(4f, s.effectiveUnits(0));
        assertEquals(ORAL, s.route(0), "the restarted come-up follows the route of the new dose");
    }

    /** FS 3.1: a dose in the onset or come-up adds units and keeps the phase and its progress. */
    @Test
    void onsetAndComeupRedoseKeepPhase() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, LIGHT, 30);
        for (int i = 0; i < 10; i++) {
            s.tick(CANNABIS, CONFIG);
        }
        s.dose(0, ORAL, LIGHT, 30);
        assertEquals(Phase.ONSET, s.phase(0));
        assertEquals(10, s.ticksInPhase(0));
        assertEquals(SMOKED, s.route(0));
        tickInto(s, Phase.COMEUP);
        s.tick(CANNABIS, CONFIG);
        s.dose(0, SMOKED, LIGHT, 30);
        assertEquals(Phase.COMEUP, s.phase(0));
        assertEquals(1, s.ticksInPhase(0));
        assertEquals(3f, s.effectiveUnits(0));
    }

    /**
     * FS 3.1: a dose in the after-effects starts a new timeline with the units of that dose. The
     * heavy dose wore off before (FS 3.3), so the new dose meets its tolerance.
     */
    @Test
    void afterRedoseStartsNewTimeline() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, HEAVY, 30);
        tickInto(s, Phase.AFTER);
        s.dose(0, SMOKED, LIGHT, 30);
        assertEquals(Phase.ONSET, s.phase(0));
        assertEquals(0, s.ticksInPhase(0));
        assertEquals(LIGHT.units(), s.units(0));
        assertTrue(s.effectiveUnits(0) < LIGHT.units(), "tolerance from the worn-off heavy dose");
    }

    @Test
    void toleranceDecaysLazily() {
        var s = stateWithCannabis();
        s.setTolerance(0, 0.6f, 0L);
        assertEquals(0.3f, s.tolerance(0, HALF_LIFE_TICKS), 1e-6f);
        assertEquals(0.6f, s.tolerance(0, 0L), 1e-6f, "reading does not apply the decay");
        s.decayTolerance(HALF_LIFE_TICKS, 1f);
        assertEquals(0.3f, s.tolerance(0, HALF_LIFE_TICKS), 1e-6f);
        s.decayTolerance(HALF_LIFE_TICKS * 3, 1f);
        assertEquals(0.075f, s.tolerance(0, HALF_LIFE_TICKS * 3), 1e-6f);
    }

    /** FS 3.2: tolerance uses the time scale too. */
    @Test
    void toleranceHalfLifeFollowsTheTimeScale() {
        var s = stateWithCannabis();
        s.setTolerance(0, 0.8f, 0L);
        s.decayTolerance(HALF_LIFE_TICKS * 2, 2f);
        assertEquals(0.4f, s.tolerance(0, HALF_LIFE_TICKS * 2), 1e-6f);
    }

    /** FS 3.3 range: tolerance is clamped to -0.3 to 0.9. */
    @Test
    void toleranceIsClamped() {
        var s = stateWithCannabis();
        s.setTolerance(0, 2f, 0L);
        assertEquals(0.9f, s.tolerance(0, 0L));
        s.setTolerance(0, -2f, 0L);
        assertEquals(-0.3f, s.tolerance(0, 0L));
    }

    /** FS 3.1: effective units are units x (1 - tolerance), and their band sets the tier. */
    @Test
    void toleranceLowersEffectiveUnits() {
        var s = stateWithCannabis();
        s.setTolerance(0, 0.5f, 0L);
        s.dose(0, SMOKED, COMMON, 30);
        assertEquals(1.5f, s.effectiveUnits(0), 1e-6f);
        assertEquals(LIGHT, s.tier(0).orElseThrow());
        s.setTolerance(0, -0.3f, 0L);
        s.dose(0, SMOKED, LIGHT, 30);
        assertEquals(5.2f, s.effectiveUnits(0), 1e-5f);
        assertEquals(COMMON, s.tier(0).orElseThrow());
    }

    /** FS 3.4: tick reports a change only when a tier or phase changed since the last report. */
    @Test
    void tickReportsOnlyTierAndPhaseChanges() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, LIGHT, 30);
        assertTrue(s.tick(CANNABIS, CONFIG), "the dose started the onset");
        for (int i = 0; i < 10; i++) {
            assertFalse(s.tick(CANNABIS, CONFIG), "nothing changed inside the onset");
        }
        s.dose(0, SMOKED, THRESHOLD, 30);
        assertFalse(s.tick(CANNABIS, CONFIG), "1.5 units are still light, and the onset continues");
        s.dose(0, SMOKED, LIGHT, 30);
        s.dose(0, SMOKED, LIGHT, 30);
        assertTrue(s.tick(CANNABIS, CONFIG), "3.5 units are common");
        assertFalse(s.tick(CANNABIS, CONFIG));

        int changes = 0;
        while (s.phase(0) != Phase.NONE) {
            if (s.tick(CANNABIS, CONFIG)) {
                changes++;
            }
        }
        assertEquals(5, changes, "come-up, peak, offset, after and the end");
        assertFalse(s.isActive(), "the end was reported, so nothing is left to tick");
    }

    /** A tier change from the tolerance decay is reported by the next tick. */
    @Test
    void toleranceDecayTierChangeIsReported() {
        var s = stateWithCannabis();
        s.setTolerance(0, 0.5f, 0L);
        s.dose(0, SMOKED, LIGHT, 30);
        s.dose(0, SMOKED, COMMON, 30);
        assertTrue(s.tick(CANNABIS, CONFIG));
        assertEquals(LIGHT, s.tier(0).orElseThrow(), "4 units at tolerance 0.5");
        s.decayTolerance(HALF_LIFE_TICKS * 10, 1f);
        assertTrue(s.tick(CANNABIS, CONFIG), "almost 4 effective units: common");
        assertEquals(COMMON, s.tier(0).orElseThrow());
    }

    @Test
    void sentStateIsNotReportedAgain() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, STRONG, 30);
        s.markSent();
        assertFalse(s.tick(CANNABIS, CONFIG), "the full state already went out");
    }

    @Test
    void clearDosesKeepsTolerance() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, STRONG, 30);
        s.setTolerance(0, 0.4f, 100L);
        s.markSent();
        s.clearDoses();
        assertEquals(Phase.NONE, s.phase(0));
        assertEquals(0f, s.effectiveUnits(0));
        assertEquals(0.4f, s.tolerance(0, 100L));
        assertTrue(s.isActive(), "the cleared doses are not reported yet");
        assertTrue(s.tick(CANNABIS, CONFIG));
        assertFalse(s.isActive());
    }

    @Test
    void nbtRoundTripKeepsDosesAndTolerance() {
        var s = stateWithCannabis();
        s.dose(0, ORAL, STRONG, 30);
        for (int i = 0; i < 7; i++) {
            s.tick(CANNABIS, CONFIG);
        }
        s.setTolerance(0, 0.25f, 500L);
        CompoundTag tag = new CompoundTag();
        s.toNbt(tag);

        var loaded = new SubstanceState();
        loaded.fromNbt(tag, CANNABIS);
        assertEquals(Phase.ONSET, loaded.phase(0));
        assertEquals(7, loaded.ticksInPhase(0));
        assertEquals(ORAL, loaded.route(0));
        assertEquals(s.effectiveUnits(0), loaded.effectiveUnits(0));
        assertEquals(0.25f, loaded.tolerance(0, 500L));
        assertFalse(loaded.tick(CANNABIS, CONFIG), "a loaded state reports nothing new");
        CompoundTag again = new CompoundTag();
        s.toNbt(again);
        assertEquals(tag, again);
    }

    /** FS 14: a saved state under an old drug id loads as the substance. */
    @Test
    void savedAliasLoadsAsTheSubstance() {
        CompoundTag weed = new CompoundTag();
        weed.putFloat("tolerance", 0.2f);
        CompoundTag entries = new CompoundTag();
        entries.put("orangesunshine:weed", weed);
        CompoundTag tag = new CompoundTag();
        tag.put("entries", entries);
        var s = new SubstanceState();
        s.fromNbt(tag, CANNABIS);
        assertEquals(0.2f, s.tolerance(0, 0L));
        CompoundTag saved = new CompoundTag();
        s.toNbt(saved);
        assertTrue(saved.getCompoundOrEmpty("entries").contains("orangesunshine:cannabis"));
    }

    /** Review Focus 2: an unknown id stays dormant, is written back unchanged and comes back with its file. */
    @Test
    void unknownIdStaysDormantAndComesBack() {
        CompoundTag removed = new CompoundTag();
        removed.putFloat("units", 6f);
        removed.putString("phase", "peak");
        removed.putInt("ticks_in_phase", 40);
        removed.putString("route", "oral");
        removed.putFloat("tolerance", 0.2f);
        CompoundTag entries = new CompoundTag();
        entries.put("orangesunshine:removed_one", removed.copy());
        CompoundTag tag = new CompoundTag();
        tag.put("entries", entries);

        var s = new SubstanceState();
        s.fromNbt(tag, CANNABIS);
        assertFalse(s.isActive(), "a dormant entry does not tick");
        CompoundTag saved = new CompoundTag();
        s.toNbt(saved);
        assertEquals(removed, saved.getCompoundOrEmpty("entries").getCompoundOrEmpty("orangesunshine:removed_one"));

        SubstanceIndex back = SubstanceIndex.of(List.of(substance("cannabis", "[]"), substance("removed_one", "[]")));
        s.resize(back);
        int index = back.indexOf(id("removed_one"));
        assertEquals(Phase.PEAK, s.phase(index));
        assertEquals(40, s.ticksInPhase(index));
        assertEquals(COMMON, s.tier(index).orElseThrow(), "6 units at tolerance 0.2");
        assertEquals(0.2f, s.tolerance(index, 0L));
    }

    /** A data pack reload that changes the index order keeps each substance's state by id. */
    @Test
    void resizeRemapsById() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, COMMON, 30);
        s.setTolerance(0, 0.1f, 0L);
        SubstanceIndex wider = SubstanceIndex.of(List.of(substance("alcohol", "[]"), substance("cannabis", "[]")));
        s.resize(wider);
        int cannabis = wider.indexOf(id("cannabis"));
        assertEquals(1, cannabis);
        assertEquals(Phase.ONSET, s.phase(cannabis));
        assertEquals(Phase.NONE, s.phase(0));
        assertEquals(0.1f, s.tolerance(cannabis, 0L));
    }

    /** A copy (player copy on respawn) does not share arrays with its source. */
    @Test
    void copyIsIndependent() {
        var s = stateWithCannabis();
        s.dose(0, SMOKED, COMMON, 30);
        var copy = new SubstanceState();
        copy.copyFrom(s);
        copy.clearDoses();
        assertEquals(Phase.ONSET, s.phase(0), "the source keeps its doses");
        assertEquals(Phase.NONE, copy.phase(0));
    }

    @Test
    void clearDosesClearsDormantDosesAndKeepsTheirTolerance() {
        CompoundTag removed = new CompoundTag();
        removed.putFloat("units", 6f);
        removed.putString("phase", "peak");
        removed.putInt("ticks_in_phase", 40);
        removed.putString("route", "oral");
        removed.putFloat("tolerance", 0.2f);
        CompoundTag entries = new CompoundTag();
        entries.put("orangesunshine:removed_one", removed);
        CompoundTag tag = new CompoundTag();
        tag.put("entries", entries);
        var s = new SubstanceState();
        s.fromNbt(tag, CANNABIS);
        s.clearDoses();
        CompoundTag saved = new CompoundTag();
        s.toNbt(saved);
        CompoundTag expected = new CompoundTag();
        expected.putFloat("tolerance", 0.2f);
        assertEquals(expected, saved.getCompoundOrEmpty("entries").getCompoundOrEmpty("orangesunshine:removed_one"));
    }

    /** Note 8b: a dose reports whether it changed the units or started a phase, so the owner syncs units inside a tier. */
    @Test
    void doseReportsWhetherItChangedTheState() {
        var s = stateWithCannabis();
        assertTrue(s.dose(0, SMOKED, LIGHT, SubstanceState.MAX_UNITS), "a first dose starts the onset");
        assertTrue(s.dose(0, SMOKED, THRESHOLD, SubstanceState.MAX_UNITS), "a dose in the onset adds units");
        for (int i = 0; i < 3; i++) {
            s.dose(0, SMOKED, HEAVY, SubstanceState.MAX_UNITS);
        }
        assertFalse(s.dose(0, SMOKED, HEAVY, SubstanceState.MAX_UNITS), "the cap absorbs a dose in the onset");
        tickInto(s, Phase.PEAK);
        assertTrue(s.dose(0, SMOKED, HEAVY, SubstanceState.MAX_UNITS), "a capped dose in the peak still restarts the come-up");
    }

    @Test
    void hasDoseFollowsThePhases() {
        var s = stateWithCannabis();
        assertFalse(s.hasDose());
        s.dose(0, SMOKED, LIGHT, SubstanceState.MAX_UNITS);
        assertTrue(s.hasDose());
        s.clearDoses();
        assertFalse(s.hasDose());
        assertTrue(s.isActive(), "the cleared dose is not reported yet");
    }

    /** The evaluator reads the phase lengths with the timing of the last tick, and the FS 3.2 defaults before it. */
    @Test
    void phaseTicksFollowTheRouteAndTheLastTick() {
        var s = stateWithCannabis();
        s.dose(0, ORAL, LIGHT, SubstanceState.MAX_UNITS);
        int[] oral = new Timeline(40, 45, 90, 300, 540).toTicks(1f, 1200);
        assertArrayEquals(oral, s.phaseTicks(0));
        SubstanceConfig fast = new SubstanceConfig();
        fast.timeScale = 0.5f;
        fast.minActiveTicks = 600;
        s.tick(CANNABIS, fast);
        assertArrayEquals(new Timeline(40, 45, 90, 300, 540).toTicks(0.5f, 600), s.phaseTicks(0));
        SubstanceState copy = new SubstanceState();
        copy.copyFrom(s);
        assertArrayEquals(s.phaseTicks(0), copy.phaseTicks(0), "a copy keeps the timing");
    }

    @Tag("alloc")
    @Test
    void tickDoesNotAllocate() {
        var s = stateWithCannabis();
        s.setTolerance(0, 0.2f, 0L);
        long[] time = {0L};
        AllocationProbe.assertNoAllocation("dose and tick", () -> {
            if (s.phase(0) == Phase.NONE) {
                s.dose(0, SMOKED, LIGHT, SubstanceState.MAX_UNITS);
            }
            s.decayTolerance(++time[0], 1f);
            s.tick(CANNABIS, CONFIG);
            s.tier(0);
        }, 20_000, 100_000);
    }

    /** FS 3.3: a dose that wears off (leaves the offset) adds {@code gain x units / 3} once, and reports it for one tick. */
    @Test
    void wornOffDoseAddsTolerance() {
        SubstanceIndex index = SubstanceIndex.of(List.of(TestSubstances.substance("x", "", "")));
        SubstanceState s = TestSubstances.sober(index);
        s.dose(0, ORAL, COMMON, SubstanceState.MAX_UNITS);
        s.setPhaseForTest(0, Phase.OFFSET, TestSubstances.TICKS[3] - 1);
        s.tick(index, CONFIG);
        assertEquals(Phase.AFTER, s.phase(0));
        assertTrue(s.woreOff(0));
        assertEquals(0.1f, s.tolerance(0, 0L), 1e-6f, "gain 0.1 x 3 units / 3");
        s.tick(index, CONFIG);
        assertFalse(s.woreOff(0));
        assertEquals(0.1f, s.tolerance(0, 0L), 1e-6f, "the after-effects add nothing");
    }

    /** Furosemide (FS 4.7): an oral dose still in its onset is cleared; other routes and later phases stay. */
    @Test
    void clearPendingOralDoses() {
        SubstanceIndex index = SubstanceIndex.of(List.of(TestSubstances.substance("a", "", ""), TestSubstances.substance("b", "", ""),
                TestSubstances.substance("c", "", "")));
        SubstanceState s = TestSubstances.sober(index);
        s.dose(0, ORAL, COMMON, SubstanceState.MAX_UNITS);
        s.dose(1, ORAL, COMMON, SubstanceState.MAX_UNITS);
        s.setPhaseForTest(1, Phase.COMEUP, 0);
        s.dose(2, SMOKED, COMMON, SubstanceState.MAX_UNITS);
        assertTrue(s.clearPendingOral());
        assertEquals(Phase.NONE, s.phase(0));
        assertEquals(0f, s.units(0));
        assertEquals(Phase.COMEUP, s.phase(1));
        assertEquals(Phase.ONSET, s.phase(2));
        assertFalse(s.clearPendingOral(), "nothing left to clear");
    }

    @Test
    void clearDoseKeepsTolerance() {
        var s = stateWithCannabis();
        s.setTolerance(0, 0.2f, 0L);
        s.dose(0, SMOKED, LIGHT, SubstanceState.MAX_UNITS);
        assertTrue(s.clearDose(0));
        assertEquals(Phase.NONE, s.phase(0));
        assertEquals(0f, s.units(0));
        assertEquals(0.2f, s.tolerance(0, 0L));
        assertFalse(s.clearDose(0));
    }
}
