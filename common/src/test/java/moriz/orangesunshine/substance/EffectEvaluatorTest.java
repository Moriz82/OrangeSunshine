package moriz.orangesunshine.substance;

import static moriz.orangesunshine.substance.TestSubstances.dose;
import static moriz.orangesunshine.substance.TestSubstances.effect;
import static moriz.orangesunshine.substance.TestSubstances.sober;
import static moriz.orangesunshine.substance.TestSubstances.substance;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import moriz.orangesunshine.effect.BreakthroughStyle;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.substance.effect.EffectEvaluator;
import moriz.orangesunshine.test.AllocationProbe;

/** FS 3.1 effect intensities of {@link EffectEvaluator} (Plan 3 Task 4). */
class EffectEvaluatorTest {
    private static final float EPSILON = 1e-6f;

    private static final SubstanceIndex INDEX = SubstanceIndex.of(List.of(
            substance("lsd", "", String.join(",",
                    effect("cognitive/ego_death", "heavy", 1f),
                    effect("visual/visual_drifting", "light", 1f),
                    effect("cognitive/paranoia", "light", 1f),
                    effect("physical/teeth_grinding", "threshold", 1f))),
            substance("psilocybin", "", effect("visual/visual_drifting", "light", 0.5f)),
            substance("grinder", "", String.join(",",
                    effect("physical/teeth_grinding", "threshold", 1f),
                    effect("physical/seizure", "heavy", 1f))),
            substance("amber", "\"tint\": 1122867,", effect("visual/colour_tinting", "threshold", 0.4f)),
            substance("violet", "\"tint\": 4478310,", effect("visual/colour_tinting", "threshold", 0.8f)),
            substance("machine", "\"geometry_style\": \"mechanical\",", String.join(",",
                    effect("visual/geometry", "threshold", 0.6f),
                    effect("visual/machinescapes", "heavy", 1f))),
            substance("lattice_free", "", effect("visual/geometry", "threshold", 0.8f)),
            substance("hangover", "", String.join(",",
                    effect("visual/visual_drifting", "light", 1f),
                    "{\"effect\": \"orangesunshine:physical/respiratory_depression\", \"start\": \"light\", \"after_only\": true}")),
            TestSubstances.ketamineLike(),
            TestSubstances.dmtLike(),
            TestSubstances.plainLike()));

    private static MutableEffectIntensities evaluate(SubstanceState state, float partialTick) {
        return evaluate(state, partialTick, true);
    }

    private static MutableEffectIntensities evaluate(SubstanceState state, float partialTick, boolean breakthroughs) {
        MutableEffectIntensities out = new MutableEffectIntensities();
        EffectEvaluator.evaluate(state, INDEX, partialTick, breakthroughs, out);
        return out;
    }

    /** Every intensity except {@code skip}. */
    private static float[] valuesExcept(MutableEffectIntensities out, EffectKey skip) {
        float[] values = new float[Effects.COUNT];
        for (int i = 0; i < values.length; i++) {
            values[i] = i == skip.index() ? 0f : out.get(i);
        }
        return values;
    }

    @Test
    void effectBelowStartTierIsZero() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.LIGHT, Phase.PEAK, 0);
        MutableEffectIntensities out = evaluate(state, 0f);
        assertEquals(0f, out.get(Effects.MEMORY_SUPPRESSION), "ego_death (alias of memory_suppression) starts at heavy");
        assertEquals(0.1f, out.get(Effects.VISUAL_DRIFTING), EPSILON, "visual_drifting starts at light: 1 of 10 units");
    }

    @Test
    void effectAtHeavyPeakIsWeight() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.HEAVY, Phase.PEAK, 0);
        assertEquals(1f, evaluate(state, 0f).get(Effects.VISUAL_DRIFTING));
    }

    @Test
    void intensityRisesLinearlyWithUnitsToHeavy() {
        SubstanceState common = sober(INDEX);
        dose(common, INDEX, "lsd", PotencyTier.COMMON, Phase.PEAK, 0);
        assertEquals(0.3f, evaluate(common, 0f).get(Effects.VISUAL_DRIFTING), EPSILON);
        SubstanceState strong = sober(INDEX);
        dose(strong, INDEX, "lsd", PotencyTier.STRONG, Phase.PEAK, 0);
        assertEquals(0.6f, evaluate(strong, 0f).get(Effects.VISUAL_DRIFTING), EPSILON);
    }

    @Test
    void timelineCurveScalesIntensityAndFollowsPartialTick() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.HEAVY, Phase.COMEUP, 50);
        assertEquals(0.75f, evaluate(state, 0f).get(Effects.VISUAL_DRIFTING), EPSILON, "150 of 200 ramp ticks");
        assertEquals(0.7525f, evaluate(state, 0.5f).get(Effects.VISUAL_DRIFTING), EPSILON, "150.5 of 200 ramp ticks");
        SubstanceState offset = sober(INDEX);
        dose(offset, INDEX, "lsd", PotencyTier.HEAVY, Phase.OFFSET, 250);
        assertEquals(0.75f, evaluate(offset, 0f).get(Effects.VISUAL_DRIFTING), EPSILON, "250 of 1000 offset ticks");
    }

    /** LSD at 5 units (0.5 of heavy) and psilocybin at heavy with weight 0.5 each give 0.5 to visual_drifting. */
    @Test
    void twoSubstancesCombineAsProbabilisticOr() {
        SubstanceState state = sober(INDEX);
        int lsd = INDEX.indexOf(TestSubstances.id("lsd"));
        state.dose(lsd, Route.ORAL, PotencyTier.COMMON, SubstanceState.MAX_UNITS);
        state.dose(lsd, Route.ORAL, PotencyTier.LIGHT, SubstanceState.MAX_UNITS);
        state.dose(lsd, Route.ORAL, PotencyTier.LIGHT, SubstanceState.MAX_UNITS);
        state.setPhaseForTest(lsd, Phase.PEAK, 0);
        dose(state, INDEX, "psilocybin", PotencyTier.HEAVY, Phase.PEAK, 0);
        assertEquals(0.75f, evaluate(state, 0f).get(Effects.VISUAL_DRIFTING), EPSILON);
    }

    @Test
    void aliasedEffectWritesToTarget() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities out = evaluate(state, 0f);
        assertEquals(1f, out.get(Effects.SHADOW_PEOPLE), "cognitive/paranoia is an alias of visual/shadow_people");
        assertEquals(1f, out.get(Effects.MEMORY_SUPPRESSION), "cognitive/ego_death is an alias of cognitive/memory_suppression");
    }

    @Test
    void omittedEffectAndSeizureWriteNothing() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "grinder", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities out = evaluate(state, 0f);
        assertTrue(out.isEmpty(), "physical/teeth_grinding is omitted; physical/seizure is written only by SeizureTrigger");
        assertEquals(0f, out.get(Effects.SEIZURE));
    }

    @Test
    void soberFrameIsSober() {
        MutableEffectIntensities out = new MutableEffectIntensities();
        EffectEvaluator.evaluate(sober(INDEX), INDEX, 0f, true, out);
        assertTrue(out.isEmpty());
        assertEquals(0, out.tintRgb());
        assertEquals(0, out.geometryStyle());
        assertEquals(-1, out.breakthroughStyle());
    }

    @Test
    void strongestTintingSubstanceSetsTint() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "amber", PotencyTier.HEAVY, Phase.PEAK, 0);
        dose(state, INDEX, "violet", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities out = evaluate(state, 0f);
        assertEquals(0x445566, out.tintRgb(), "violet tints at 0.8, amber at 0.4");
        assertEquals(1f - 0.6f * 0.2f, out.get(Effects.COLOUR_TINTING), EPSILON);

        SubstanceState amberStronger = sober(INDEX);
        dose(amberStronger, INDEX, "amber", PotencyTier.HEAVY, Phase.PEAK, 0);
        dose(amberStronger, INDEX, "violet", PotencyTier.HEAVY, Phase.OFFSET, 800);
        assertEquals(0x112233, evaluate(amberStronger, 0f).tintRgb(), "violet in its offset tints at 0.16, amber at 0.4");
    }

    /** Ruling P3-R12: the strongest geometry substance sets its style, and a winner without a style sets none. */
    @Test
    void strongestGeometrySubstanceSetsItsStyle() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "machine", PotencyTier.COMMON, Phase.PEAK, 0);
        dose(state, INDEX, "lattice_free", PotencyTier.COMMON, Phase.OFFSET, 900);
        MutableEffectIntensities out = evaluate(state, 0f);
        assertEquals(GeometryStyle.MECHANICAL.ordinal(), out.geometryStyle());
        assertEquals(1f - 0.82f * 0.976f, out.get(Effects.GEOMETRY), 1e-5f,
                "machine 0.3 x 0.6 with lattice_free 0.1 x 0.3 x 0.8");

        MutableEffectIntensities styled = new MutableEffectIntensities();
        styled.setGeometryStyle(GeometryStyle.ORGANIC.ordinal());
        SubstanceState unstyledWins = sober(INDEX);
        dose(unstyledWins, INDEX, "machine", PotencyTier.COMMON, Phase.OFFSET, 900);
        dose(unstyledWins, INDEX, "lattice_free", PotencyTier.COMMON, Phase.PEAK, 0);
        EffectEvaluator.evaluate(unstyledWins, INDEX, 0f, true, styled);
        assertEquals(GeometryStyle.ORGANIC.ordinal(), styled.geometryStyle(), "the winner has no style, so the sink keeps its style");
    }

    /** Ruling P4-R19: machinescapes is a key of its own, so it never lifts a substance past its geometry level. */
    @Test
    void machinescapesIsItsOwnKey() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "machine", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities out = evaluate(state, 0f);
        assertEquals(1f, out.get(Effects.MACHINESCAPES), EPSILON);
        assertEquals(0.6f, out.get(Effects.GEOMETRY), EPSILON, "only the geometry entry writes geometry");
    }

    /** FS 4.9 mark ‡: an after-only effect acts only in the after-effects, falling from 1 to 0 over them. */
    @Test
    void afterOnlyEffectActsOnlyInTheAfterEffects() {
        SubstanceState peak = sober(INDEX);
        dose(peak, INDEX, "hangover", PotencyTier.HEAVY, Phase.PEAK, 0);
        assertEquals(0f, evaluate(peak, 0f).get(Effects.RESPIRATORY_DEPRESSION));

        SubstanceState after = sober(INDEX);
        dose(after, INDEX, "hangover", PotencyTier.HEAVY, Phase.AFTER, 0);
        MutableEffectIntensities start = evaluate(after, 0f);
        assertEquals(1f, start.get(Effects.RESPIRATORY_DEPRESSION));
        assertEquals(0f, start.get(Effects.VISUAL_DRIFTING), "the main curve is 0 in the after-effects");

        SubstanceState late = sober(INDEX);
        dose(late, INDEX, "hangover", PotencyTier.HEAVY, Phase.AFTER, 500);
        assertEquals(0.5f, evaluate(late, 0f).get(Effects.RESPIRATORY_DEPRESSION), EPSILON);
    }

    /** Owner decision P4-R6: only the heavy tier breaks through. Two strong doses (6 + 6 units) reach heavy by stacking. */
    @Test
    void breakthroughOnlyAtHeavy() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "dmt_like", PotencyTier.STRONG, Phase.PEAK, 0);
        MutableEffectIntensities strong = evaluate(state, 0f, true);
        assertEquals(0f, strong.get(Effects.BREAKTHROUGH), "6 units are strong, not heavy");
        assertEquals(-1, strong.breakthroughStyle());
        assertEquals(0.6f, strong.get(Effects.TRACERS), EPSILON, "the other effects still act below heavy");

        dose(state, INDEX, "dmt_like", PotencyTier.STRONG, Phase.PEAK, 0);
        MutableEffectIntensities heavy = evaluate(state, 0f, true);
        assertEquals(1f, heavy.get(Effects.BREAKTHROUGH), EPSILON, "6 + 6 units: heavy by stacking");
        assertEquals(BreakthroughStyle.DMT.ordinal(), heavy.breakthroughStyle());
    }

    @Test
    void breakthroughFollowsTheCurve() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "ketamine_like", PotencyTier.HEAVY, Phase.COMEUP, 50);
        float expected = Timeline.curve(Phase.COMEUP, 50.5f, TestSubstances.TICKS);
        assertEquals(0.7525f, expected, EPSILON, "half way through the come-up");
        MutableEffectIntensities out = evaluate(state, 0.5f, true);
        assertEquals(expected, out.get(Effects.BREAKTHROUGH), EPSILON);
        assertEquals(BreakthroughStyle.KETAMINE.ordinal(), out.breakthroughStyle());
    }

    /** The substance with the highest breakthrough intensity sets the style, whatever its index. */
    @Test
    void breakthroughStyleFromStrongest() {
        SubstanceState dmtStronger = sober(INDEX);
        dose(dmtStronger, INDEX, "dmt_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        dose(dmtStronger, INDEX, "ketamine_like", PotencyTier.HEAVY, Phase.COMEUP, 0);
        MutableEffectIntensities out = evaluate(dmtStronger, 0f, true);
        assertEquals(BreakthroughStyle.DMT.ordinal(), out.breakthroughStyle(), "dmt at 1, ketamine at 0.5");
        assertEquals(1f, out.get(Effects.BREAKTHROUGH), EPSILON);

        SubstanceState ketamineStronger = sober(INDEX);
        dose(ketamineStronger, INDEX, "dmt_like", PotencyTier.HEAVY, Phase.OFFSET, 500);
        dose(ketamineStronger, INDEX, "ketamine_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        assertEquals(BreakthroughStyle.KETAMINE.ordinal(), evaluate(ketamineStronger, 0f, true).breakthroughStyle(),
                "ketamine at 1, dmt at 0.5");

        // SubstanceIndex sorts by id, so dmt_like comes before ketamine_like.
        assertTrue(INDEX.indexOf(TestSubstances.id("dmt_like")) < INDEX.indexOf(TestSubstances.id("ketamine_like")));
        SubstanceState tie = sober(INDEX);
        dose(tie, INDEX, "dmt_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        dose(tie, INDEX, "ketamine_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        assertEquals(BreakthroughStyle.DMT.ordinal(), evaluate(tie, 0f, true).breakthroughStyle(),
                "a tie keeps the first substance in index order");
    }

    @Test
    void nonBreakthroughSubstanceNeverWritesIt() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "plain_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities out = evaluate(state, 0f, true);
        assertEquals(1f, out.get(Effects.TRACERS));
        assertEquals(0f, out.get(Effects.BREAKTHROUGH));
        assertEquals(-1, out.breakthroughStyle());
    }

    /**
     * Only the {@code breakthrough} field drives {@code visual/breakthrough}. An {@code effects} entry that names the key
     * is skipped, so a data file cannot write it without the field, even at heavy with the switch on.
     */
    @Test
    void breakthroughEffectEntryWithoutFieldWritesNothing() {
        SubstanceIndex index = SubstanceIndex.of(List.of(substance("listed_only", "", String.join(",",
                effect("visual/breakthrough", "heavy", 1f),
                effect("visual/tracers", "threshold", 1f)))));
        SubstanceState state = sober(index);
        dose(state, index, "listed_only", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities out = new MutableEffectIntensities();
        EffectEvaluator.evaluate(state, index, 0f, true, out);
        assertEquals(1f, out.get(Effects.TRACERS), "the substance is at its heavy peak");
        assertEquals(0f, out.get(Effects.BREAKTHROUGH));
        assertEquals(-1, out.breakthroughStyle());
    }

    /** Owner decision P4-R6: with the switch off the six substances behave like every other substance at heavy. */
    @Test
    void breakthroughSwitchOffWritesNothing() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "dmt_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        dose(state, INDEX, "lsd", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities on = evaluate(state, 0f, true);
        assertEquals(1f, on.get(Effects.BREAKTHROUGH));
        MutableEffectIntensities off = evaluate(state, 0f, false);
        assertEquals(0f, off.get(Effects.BREAKTHROUGH));
        assertEquals(-1, off.breakthroughStyle());
        assertEquals(1f, off.get(Effects.TRACERS), "every other effect is unchanged");
        assertArrayEquals(valuesExcept(on, Effects.BREAKTHROUGH), valuesExcept(off, Effects.BREAKTHROUGH), 0f);
    }

    @Tag("alloc")
    @Test
    void evaluateDoesNotAllocate() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.HEAVY, Phase.PEAK, 0);
        dose(state, INDEX, "amber", PotencyTier.COMMON, Phase.COMEUP, 20);
        dose(state, INDEX, "machine", PotencyTier.STRONG, Phase.OFFSET, 300);
        dose(state, INDEX, "hangover", PotencyTier.HEAVY, Phase.AFTER, 10);
        dose(state, INDEX, "dmt_like", PotencyTier.HEAVY, Phase.PEAK, 0);
        MutableEffectIntensities out = new MutableEffectIntensities();
        AllocationProbe.assertNoAllocation("evaluate", () -> {
            out.clear();
            EffectEvaluator.evaluate(state, INDEX, 0.5f, true, out);
        }, 20_000, 100_000);
    }
}
