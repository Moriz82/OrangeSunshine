package moriz.orangesunshine.client.render.backend;

import static moriz.orangesunshine.client.effect.TestFrames.allOne;
import static moriz.orangesunshine.client.effect.TestFrames.allOneAtSize;
import static moriz.orangesunshine.client.effect.TestFrames.allOneWithBreakthrough;
import static moriz.orangesunshine.client.effect.TestFrames.directorOnly;
import static moriz.orangesunshine.client.effect.TestFrames.only;
import static moriz.orangesunshine.client.effect.TestFrames.sober;
import static moriz.orangesunshine.effect.Effects.COLOUR_SHIFTING;
import static moriz.orangesunshine.effect.Effects.ENVIRONMENTAL_PATTERNING;
import static moriz.orangesunshine.effect.Effects.GEOMETRY;
import static moriz.orangesunshine.effect.Effects.SYMMETRICAL_TEXTURE_REPETITION;
import static moriz.orangesunshine.effect.Effects.TEXTURE_LIQUIDATION;
import static moriz.orangesunshine.effect.Effects.VISUAL_DRIFTING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.LibraryDoc;
import org.junit.jupiter.api.Test;

class PassPlannerTest {
    private final PassPlan p = new PassPlan();

    @Test
    void soberPlansNothing() {
        PassPlanner.plan(sober(), QualityMode.FULL, p);
        assertTrue(p.isEmpty());
        assertEquals(0, p.fullResPasses());
        assertEquals(0, p.lowResPasses());
        assertFalse(p.copyMainFirst());
    }

    @Test
    void allEffectsFitBudget() {
        PassPlanner.plan(allOne(), QualityMode.FULL, p);
        assertTrue(p.fullResPasses() <= 3);
        assertTrue(p.lowResPasses() <= 4);
        assertTrue(p.fullScreenEquivalent() <= 4f);
        // Library section 2: 3 full-resolution passes plus 4 at 1/16 of the pixels.
        assertEquals(3.25f, p.fullScreenEquivalent(), 1e-6f);
    }

    @Test
    void singlePassCopiesMainFirst() {
        PassPlanner.plan(only(Effects.COLOUR_TINTING), QualityMode.FULL, p);
        assertEquals(1, p.fullResPasses());
        assertTrue(p.copyMainFirst());
        PassPlanner.plan(only(Effects.FIELD_OF_VIEW_ALTERATION), QualityMode.FULL, p);
        assertEquals(2, p.fullResPasses());
        assertFalse(p.copyMainFirst());
    }

    @Test
    void reducedUsesOnePassAndNoDepth() {
        PassPlanner.plan(allOne(), QualityMode.REDUCED, p);
        assertEquals(1, p.fullResPasses());
        assertEquals(0, p.lowResPasses());
        assertEquals(0, p.mask() & (PassPlan.DEPTH | PassPlan.LOWRES | PassPlan.TEMPORAL));
        assertTrue((p.mask() & PassPlan.REDUCED) != 0);
    }

    @Test
    void offPlansNoScreenPass() {
        PassPlanner.plan(allOne(), QualityMode.OFF, p);
        assertEquals(0, p.fullResPasses());
        assertTrue(p.isEmpty());
    }

    @Test
    void zeroSizeYieldsEmptyPlan() {
        PassPlanner.plan(allOneAtSize(0, 0), QualityMode.FULL, p);
        assertTrue(p.isEmpty());
        PassPlanner.plan(allOneAtSize(1920, 0), QualityMode.REDUCED, p);
        assertTrue(p.isEmpty());
    }

    @Test
    void nonScreenEffectsPlanNoPass() {
        PassPlanner.plan(only(Effects.STIMULATION), QualityMode.FULL, p);
        assertTrue(p.isEmpty());
        PassPlanner.plan(only(Effects.STIMULATION), QualityMode.REDUCED, p);
        assertTrue(p.isEmpty());
    }

    @Test
    void passMasksFollowLibrary() {
        for (EffectKey k : Effects.all()) {
            assertEquals(LibraryDoc.passMask(k), ShaderModules.passMaskOf(k), k.toString());
        }
    }

    /**
     * Ruling P4-R20 section 1: a colour that belongs to a surface is drawn in F1, so F2 samples a frame that already
     * holds it. Geometry keeps its screen form (levels 1 to 4) in F2.
     */
    @Test
    void surfaceColourIsPlannedInWarp() {
        for (EffectKey k : List.of(COLOUR_SHIFTING, ENVIRONMENTAL_PATTERNING)) {
            PassPlanner.plan(only(k), QualityMode.FULL, p);
            assertEquals(PassPlan.WARP | PassPlan.DEPTH, p.mask(), k.toString());
        }
        for (EffectKey k : List.of(GEOMETRY, Effects.MACHINESCAPES)) {
            PassPlanner.plan(only(k), QualityMode.FULL, p);
            assertEquals(PassPlan.WARP | PassPlan.COMPOSITE | PassPlan.DEPTH, p.mask(), k.toString());
        }
    }

    /** Ruling P4-R19: disconnection adds a recession (F1). Ruling P4-R20: the temperature key adds a heat shimmer (F1). */
    @Test
    void recessionAndShimmerPlanWarp() {
        PassPlanner.plan(only(Effects.VISUAL_DISCONNECTION), QualityMode.FULL, p);
        assertEquals(PassPlan.WARP | PassPlan.COMPOSITE, p.mask());
        PassPlanner.plan(only(Effects.TEMPERATURE_REGULATION_SUPPRESSION), QualityMode.FULL, p);
        assertEquals(PassPlan.WARP, p.mask());
    }

    @Test
    void slicingPlansTemporal() {
        PassPlanner.plan(only(Effects.SCENERY_SLICING), QualityMode.FULL, p);
        assertTrue((p.mask() & PassPlan.TEMPORAL) != 0);
        assertEquals(0, p.mask() & PassPlan.WARP);
    }

    @Test
    void slicingReducedIsSinglePass() {
        PassPlanner.plan(only(Effects.SCENERY_SLICING), QualityMode.REDUCED, p);
        assertEquals(1, p.fullResPasses());
        assertTrue(p.copyMainFirst());
    }

    @Test
    void surfaceEffectsNeedDepth() {
        for (EffectKey k : List.of(SYMMETRICAL_TEXTURE_REPETITION, ENVIRONMENTAL_PATTERNING, COLOUR_SHIFTING, VISUAL_DRIFTING, GEOMETRY,
                TEXTURE_LIQUIDATION)) {
            PassPlanner.plan(only(k), QualityMode.FULL, p);
            assertTrue((p.mask() & PassPlan.DEPTH) != 0, k.toString());
        }
    }

    @Test
    void breakthroughPlansWarpAndComposite() {
        PassPlanner.plan(only(Effects.BREAKTHROUGH), QualityMode.FULL, p);
        int bits = PassPlan.WARP | PassPlan.COMPOSITE | PassPlan.DEPTH;
        assertEquals(bits, p.mask() & bits);
    }

    @Test
    void returningDirectorKeepsLayerPlanned() {
        EffectFrame f = directorOnly(4, 0.3f);
        assertFalse(f.isSober());
        PassPlanner.plan(f, QualityMode.FULL, p);
        assertTrue((p.mask() & PassPlan.COMPOSITE) != 0);
        PassPlanner.plan(f, QualityMode.REDUCED, p);
        assertEquals(1, p.fullResPasses());
    }

    @Test
    void allEffectsWithBreakthroughFitBudget() {
        PassPlanner.plan(allOneWithBreakthrough(), QualityMode.FULL, p);
        assertTrue(p.fullResPasses() <= 3 && p.fullScreenEquivalent() <= 4f);
    }

    @Test
    void afterImagesAddTheFourthLowResPass() {
        PassPlanner.plan(only(Effects.VISUAL_HAZE), QualityMode.FULL, p);
        assertEquals(3, p.lowResPasses());
        assertEquals(0, p.mask() & PassPlan.AFTER);
        PassPlanner.plan(only(Effects.AFTER_IMAGES), QualityMode.FULL, p);
        assertEquals(4, p.lowResPasses());
        assertTrue((p.mask() & PassPlan.AFTER) != 0);
        assertEquals(1f + 4f / 16f, p.fullScreenEquivalent(), 1e-6f);
    }
}
