package moriz.orangesunshine.substance;

import static moriz.orangesunshine.substance.TestSubstances.dose;
import static moriz.orangesunshine.substance.TestSubstances.effect;
import static moriz.orangesunshine.substance.TestSubstances.sober;
import static moriz.orangesunshine.substance.TestSubstances.substance;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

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
                    "{\"effect\": \"orangesunshine:physical/respiratory_depression\", \"start\": \"light\", \"after_only\": true}"))));

    private static MutableEffectIntensities evaluate(SubstanceState state, float partialTick) {
        MutableEffectIntensities out = new MutableEffectIntensities();
        EffectEvaluator.evaluate(state, INDEX, partialTick, out);
        return out;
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
        EffectEvaluator.evaluate(sober(INDEX), INDEX, 0f, out);
        assertTrue(out.isEmpty());
        assertEquals(0, out.tintRgb());
        assertEquals(0, out.geometryStyle());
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
                "machine 0.3 x 0.6 (machinescapes starts at heavy) with lattice_free 0.1 x 0.3 x 0.8");

        MutableEffectIntensities styled = new MutableEffectIntensities();
        styled.setGeometryStyle(GeometryStyle.ORGANIC.ordinal());
        SubstanceState unstyledWins = sober(INDEX);
        dose(unstyledWins, INDEX, "machine", PotencyTier.COMMON, Phase.OFFSET, 900);
        dose(unstyledWins, INDEX, "lattice_free", PotencyTier.COMMON, Phase.PEAK, 0);
        EffectEvaluator.evaluate(unstyledWins, INDEX, 0f, styled);
        assertEquals(GeometryStyle.ORGANIC.ordinal(), styled.geometryStyle(), "the winner has no style, so the sink keeps its style");
    }

    @Test
    void machinescapesWritesGeometry() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "machine", PotencyTier.HEAVY, Phase.PEAK, 0);
        assertEquals(1f, evaluate(state, 0f).get(Effects.GEOMETRY), "visual/machinescapes is an alias of visual/geometry");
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

    @Tag("alloc")
    @Test
    void evaluateDoesNotAllocate() {
        SubstanceState state = sober(INDEX);
        dose(state, INDEX, "lsd", PotencyTier.HEAVY, Phase.PEAK, 0);
        dose(state, INDEX, "amber", PotencyTier.COMMON, Phase.COMEUP, 20);
        dose(state, INDEX, "machine", PotencyTier.STRONG, Phase.OFFSET, 300);
        dose(state, INDEX, "hangover", PotencyTier.HEAVY, Phase.AFTER, 10);
        MutableEffectIntensities out = new MutableEffectIntensities();
        AllocationProbe.assertNoAllocation("evaluate", () -> {
            out.clear();
            EffectEvaluator.evaluate(state, INDEX, 0.5f, out);
        }, 20_000, 100_000);
    }
}
