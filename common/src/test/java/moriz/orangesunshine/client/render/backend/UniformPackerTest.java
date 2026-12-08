package moriz.orangesunshine.client.render.backend;

import static moriz.orangesunshine.client.effect.TestFrames.allOne;
import static moriz.orangesunshine.client.effect.TestFrames.directorOnly;
import static moriz.orangesunshine.client.effect.TestFrames.only;
import static moriz.orangesunshine.client.effect.TestFrames.sober;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.effect.TestFrames;
import moriz.orangesunshine.client.render.fx.PhaseClocks;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.test.AllocationProbe;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class UniformPackerTest {
    private final UniformTarget t = new UniformTarget();
    private final PassPlan p = new PassPlan();

    private float get(int block, int offset) {
        return t.buffer(block).getFloat(offset);
    }

    @Test
    void soberPackWritesNothing() {
        UniformPacker.pack(sober(), QualityMode.FULL, t);
        assertEquals(0, t.writesSinceClear());
    }

    @Test
    void offPackWritesNothing() {
        UniformPacker.pack(allOne(), QualityMode.OFF, t);
        assertEquals(0, t.writesSinceClear());
    }

    @Test
    void buffersHaveBlockSizesAndAreDirect() {
        int[] sizes = {UberLayout.WARP_SIZE, UberLayout.COMPOSITE_SIZE, UberLayout.TEMPORAL_SIZE, UberLayout.LOWRES_SIZE,
                UberLayout.VIEW_SIZE};
        for (int block = 0; block < sizes.length; block++) {
            ByteBuffer b = t.buffer(block);
            assertTrue(b.isDirect());
            assertEquals(sizes[block], b.capacity());
            assertSame(b, t.buffer(block));
        }
    }

    @Test
    void combineOperations() {
        int c = UniformTarget.COMPOSITE;
        t.max(c, UberLayout.Composite.GEO_ALPHA, 0.3f);
        t.max(c, UberLayout.Composite.GEO_ALPHA, 0.2f);
        assertEquals(0.3f, get(c, UberLayout.Composite.GEO_ALPHA));
        t.add(c, UberLayout.Composite.ENHANCE, 0.25f);
        t.add(c, UberLayout.Composite.ENHANCE, -0.5f);
        assertEquals(-0.25f, get(c, UberLayout.Composite.ENHANCE));
        // min over the active writers: the first write sets the value, the zeroed buffer does not count.
        t.min(c, UberLayout.Composite.SCENE_DIM, 0.85f);
        assertEquals(0.85f, get(c, UberLayout.Composite.SCENE_DIM));
        t.min(c, UberLayout.Composite.SCENE_DIM, 0.95f);
        assertEquals(0.85f, get(c, UberLayout.Composite.SCENE_DIM));
        int w = UniformTarget.WARP;
        t.maxAbs(w, UberLayout.Warp.TWIST_AMOUNT, 0.2f);
        t.maxAbs(w, UberLayout.Warp.TWIST_AMOUNT, -0.5f);
        t.maxAbs(w, UberLayout.Warp.TWIST_AMOUNT, 0.3f);
        assertEquals(-0.5f, get(w, UberLayout.Warp.TWIST_AMOUNT));
        t.set(w, UberLayout.Warp.TWIST_RADIUS, 0.7f);
        assertTrue(t.isWritten(w, UberLayout.Warp.TWIST_RADIUS));
        assertEquals(10, t.writesSinceClear());
        t.clearAll();
        assertEquals(0, t.writesSinceClear());
        assertEquals(0f, get(c, UberLayout.Composite.GEO_ALPHA));
        assertEquals(false, t.isWritten(w, UberLayout.Warp.TWIST_RADIUS));
    }

    @Test
    void setMatrixWritesColumnMajor() {
        Matrix4f m = new Matrix4f().translation(1f, 2f, 3f);
        t.setMatrix(UniformTarget.VIEW, UberLayout.View.VIEW_PROJ, m);
        assertEquals(1f, get(UniformTarget.VIEW, UberLayout.View.VIEW_PROJ));
        assertEquals(1f, get(UniformTarget.VIEW, UberLayout.View.VIEW_PROJ + 48));
        assertEquals(2f, get(UniformTarget.VIEW, UberLayout.View.VIEW_PROJ + 52));
        assertEquals(3f, get(UniformTarget.VIEW, UberLayout.View.VIEW_PROJ + 56));
        assertEquals(0, t.buffer(UniformTarget.VIEW).position());
    }

    @Test
    void commonFieldsAndViewBlockWhenDepthPlanned() {
        EffectFrame f = only(Effects.VISUAL_DRIFTING);
        f.viewProj().translation(4f, 5f, 6f);
        f.invViewProj().translation(-4f, -5f, -6f);
        f.cameraPosFrac().set(1.5f, 2.5f, 59.5f);
        f.setView(512f, 0f, 0f);
        UniformPacker.pack(f, QualityMode.FULL, t);
        int w = UniformTarget.WARP;
        assertEquals(f.timeSeconds(), get(w, UberLayout.Warp.TIME));
        assertEquals(1f / TestFrames.WIDTH, get(w, UberLayout.Warp.INV_WIDTH));
        assertEquals(1f / TestFrames.HEIGHT, get(w, UberLayout.Warp.INV_HEIGHT));
        assertEquals(1f, get(w, UberLayout.Warp.USE_DEPTH));
        assertEquals(42f, get(w, UberLayout.Warp.SEED));
        int v = UniformTarget.VIEW;
        assertEquals(4f, get(v, UberLayout.View.VIEW_PROJ + 48));
        assertEquals(-5f, get(v, UberLayout.View.INV_VIEW_PROJ + 52));
        assertEquals(1.5f, get(v, UberLayout.View.CAMERA_POS_FRAC));
        assertEquals(59.5f, get(v, UberLayout.View.CAMERA_POS_FRAC + 8));
        assertEquals(512f, get(v, UberLayout.View.FAR_PLANE));
        // Drifting is F1 only: the composite block is not used.
        assertEquals(false, t.isWritten(UniformTarget.COMPOSITE, UberLayout.Composite.TIME));
    }

    @Test
    void noViewBlockWithoutDepth() {
        UniformPacker.pack(only(Effects.COLOUR_TINTING), QualityMode.FULL, t);
        assertEquals(0f, get(UniformTarget.COMPOSITE, UberLayout.Composite.USE_DEPTH));
        assertEquals(1f, get(UniformTarget.COMPOSITE, UberLayout.Composite.WORLD_VIS));
        for (int offset = 0; offset < UberLayout.VIEW_SIZE; offset += 4) {
            assertEquals(false, t.isWritten(UniformTarget.VIEW, offset));
        }
    }

    @Test
    void reducedWritesNoDepth() {
        UniformPacker.pack(allOne(), QualityMode.REDUCED, t);
        assertEquals(0f, get(UniformTarget.WARP, UberLayout.Warp.USE_DEPTH));
        assertEquals(0f, get(UniformTarget.COMPOSITE, UberLayout.Composite.USE_DEPTH));
        assertEquals(false, t.isWritten(UniformTarget.VIEW, UberLayout.View.FAR_PLANE));
        // The reduced pass reads OsWarp, OsComposite and OsTemporal (ruling P4-R9 C4).
        assertEquals(1f / TestFrames.HEIGHT, get(UniformTarget.TEMPORAL, UberLayout.Temporal.INV_HEIGHT));
        assertEquals(1f / TestFrames.WIDTH, get(UniformTarget.WARP, UberLayout.Warp.INV_WIDTH));
    }

    @Test
    void directorOnlyFrameWritesWorldVis() {
        UniformPacker.pack(directorOnly(4, 0.3f), QualityMode.FULL, t);
        assertEquals(0.3f, get(UniformTarget.COMPOSITE, UberLayout.Composite.WORLD_VIS));
    }

    @Test
    void packAdvancesClocksOnceAndWritesPhaseFields() {
        EffectFrame f = only(Effects.COLOUR_SHIFTING);
        // No module is registered before Task 7, so the test requests the rate as a module would.
        t.clocks().request(PhaseClocks.SHIFT, 0.125f);
        UniformPacker.pack(f, QualityMode.FULL, t);
        assertEquals(0.125f, t.clocks().rate(PhaseClocks.SHIFT), 1e-6f);
        assertEquals(0.125f * f.shaderStepSeconds(), get(UniformTarget.COMPOSITE, UberLayout.Composite.SHIFT_PHASE), 1e-6f);
        // An unrequested clock writes no phase field.
        assertEquals(false, t.isWritten(UniformTarget.COMPOSITE, UberLayout.Composite.GEO_PHASE));
    }

    @Test
    void photosensitivityFlagReachesTheClocks() {
        t.clocks().request(PhaseClocks.HEART, 6f);
        UniformPacker.pack(only(Effects.INCREASED_HEART_RATE), QualityMode.FULL, t);
        assertEquals(3f, t.clocks().rate(PhaseClocks.HEART), 1e-6f);
        t.clocks().request(PhaseClocks.HEART, 6f);
        UniformPacker.pack(only(Effects.INCREASED_HEART_RATE), QualityMode.FULL, false, t);
        assertEquals(6f, t.clocks().rate(PhaseClocks.HEART), 1e-6f);
    }

    @Test
    void packClearsThePreviousFrame() {
        UniformPacker.pack(allOne(), QualityMode.FULL, t);
        t.set(UniformTarget.COMPOSITE, UberLayout.Composite.GEO_ALPHA, 0.5f);
        UniformPacker.pack(only(Effects.COLOUR_TINTING), QualityMode.FULL, t);
        assertEquals(0f, get(UniformTarget.COMPOSITE, UberLayout.Composite.GEO_ALPHA));
    }

    /**
     * Task 4 review Minor 1: the backend reads the packer's plan, so a sober frame after a drugged frame must leave
     * an empty plan. It writes no buffer: the drugged frame's bytes stay, and no upload follows an empty plan.
     */
    @Test
    void soberFrameAfterADruggedFrameLeavesAnEmptyPlan() {
        UniformPacker.pack(allOne(), QualityMode.FULL, t);
        assertFalse(t.plan.isEmpty());
        int writes = t.writesSinceClear();
        float worldVis = get(UniformTarget.COMPOSITE, UberLayout.Composite.WORLD_VIS);
        UniformPacker.pack(sober(), QualityMode.FULL, t);
        assertTrue(t.plan.isEmpty());
        assertEquals(writes, t.writesSinceClear());
        assertEquals(worldVis, get(UniformTarget.COMPOSITE, UberLayout.Composite.WORLD_VIS));
    }

    /** A module of the test: it writes through {@code action} when its key is active. */
    private record Probe(EffectKey key, int passMask, java.util.function.BiConsumer<EffectFrame, UniformTarget> action)
            implements ShaderModule {
        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            action.accept(f, out);
        }
    }

    /**
     * Task 4 review Minor 5, through {@code pack}: the modules run first, then the world caps, then the
     * photosensitivity limit, then one clock advance. The phase field carries the clamped rate times the step.
     */
    @Test
    void packOrderIsModulesThenWorldCapsThenPhotosensitivityThenClockAdvance() {
        float[] requestedInModule = new float[1];
        ShaderModule[] modules = {new Probe(Effects.GEOMETRY, PassPlan.COMPOSITE, (f, out) -> {
            out.max(UniformTarget.COMPOSITE, UberLayout.Composite.GEO_ALPHA, 0.9f);
            out.clocks().request(PhaseClocks.GEO, 6f);
            out.clocks().request(PhaseClocks.SHIFT, 5f);
            requestedInModule[0] = out.clocks().requestedRate(PhaseClocks.GEO);
        })};
        EffectFrame f = TestFrames.shaderStep(only(Effects.GEOMETRY), 0.01f);
        UniformPacker.pack(f, QualityMode.FULL, true, t, modules);
        assertEquals(6f, requestedInModule[0], "the limit runs after the modules");
        assertEquals(0.6f, get(UniformTarget.COMPOSITE, UberLayout.Composite.GEO_ALPHA), "world cap after the modules");
        assertEquals(3f, t.clocks().rate(PhaseClocks.GEO), 1e-6f, "the 3 Hz limit before the advance");
        assertEquals(0.03f, get(UniformTarget.COMPOSITE, UberLayout.Composite.GEO_PHASE), 1e-6f);
        // Colour shifting keeps luminance, so the limit leaves its rate alone (library section 1).
        assertEquals(5f, t.clocks().rate(PhaseClocks.SHIFT), 1e-6f);
        assertEquals(0.05f, get(UniformTarget.COMPOSITE, UberLayout.Composite.SHIFT_PHASE), 1e-6f);
    }

    /** Task 4 review Minor 5: the reduced pass reads OsWarp and OsComposite, so it gets their phase fields. */
    @Test
    void reducedWritesWarpAndCompositePhaseFields() {
        ShaderModule[] modules = {
                new Probe(Effects.VISUAL_DRIFTING, PassPlan.WARP | PassPlan.DEPTH,
                        (f, out) -> out.clocks().request(PhaseClocks.DRIFT, 0.5f)),
                new Probe(Effects.COLOUR_SHIFTING, PassPlan.COMPOSITE | PassPlan.DEPTH,
                        (f, out) -> out.clocks().request(PhaseClocks.SHIFT, 0.125f))};
        EffectFrame f = TestFrames.shaderStep(TestFrames.sober(), 0.1f);
        TestFrames.set(f, Effects.VISUAL_DRIFTING, 1f);
        TestFrames.set(f, Effects.COLOUR_SHIFTING, 1f);
        UniformPacker.pack(f, QualityMode.REDUCED, true, t, modules);
        assertEquals(PassPlan.REDUCED, t.plan.mask());
        assertEquals(0.05f, get(UniformTarget.WARP, UberLayout.Warp.DRIFT_PHASE), 1e-6f);
        assertEquals(0.0125f, get(UniformTarget.COMPOSITE, UberLayout.Composite.SHIFT_PHASE), 1e-6f);
        assertFalse(t.isWritten(UniformTarget.VIEW, UberLayout.View.FAR_PLANE));
    }

    @Tag("alloc")
    @Test
    void planAndPackDoNotAllocate() {
        EffectFrame allOne = allOne();
        AllocationProbe.assertNoAllocation("plan+pack", () -> {
            PassPlanner.plan(allOne, QualityMode.FULL, p);
            UniformPacker.pack(allOne, QualityMode.FULL, t);
            UniformPacker.pack(allOne, QualityMode.REDUCED, false, t);
        }, 20_000, 100_000);
    }
}
