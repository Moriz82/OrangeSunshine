package moriz.orangesunshine.client.render.backend;

import static moriz.orangesunshine.client.effect.TestFrames.allOne;
import static moriz.orangesunshine.client.effect.TestFrames.directorOnly;
import static moriz.orangesunshine.client.effect.TestFrames.only;
import static moriz.orangesunshine.client.effect.TestFrames.sober;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.BEND_AMOUNT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.BREATHE_AMOUNT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.BREATHE_TARGET;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.CUBE_GAP;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.CUBE_ROT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.CUBE_SIZE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.CUBE_WOBBLE_PHASE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DEPTH_WARP;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DOUBLE_ALPHA;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DOUBLE_ANGLE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DOUBLE_DIST;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DRIFT_AMP;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DRIFT_LARGE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DRIFT_LARGE_MIX;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DRIFT_LEVEL;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.DRIFT_SMALL;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.FLOW_AMOUNT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.HEAT_AMOUNT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.LENS_WARP;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.NEAR_SCALE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.ORB_SIZE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.SYM_AMOUNT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.SYM_AXES;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.SYM_TILE_LEVEL;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.TWIST_AMOUNT;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.TWIST_RADIUS;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.USE_DEPTH;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.VIBRATE;
import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.VIBRATE_TAPS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.util.function.Consumer;
import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.effect.TestFrames;
import moriz.orangesunshine.client.render.fx.PhaseClocks;
import moriz.orangesunshine.client.render.fx.WarpModules;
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
        // A key that plans F2 and requests no clock. Colour shifting is planned in F1 (ruling P4-R20).
        EffectFrame f = only(Effects.COLOUR_TINTING);
        // The test requests the rate as a module would.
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

    // Task 8: the warp-pass modules (library section 4.1 rows).

    /** A change applied to the frame of {@link #packOnly} before it packs. */
    private interface Mod extends Consumer<EffectFrame> {
    }

    /** Marks a {@link #packOnly} call that packs {@value #SETTLE_FRAMES} frames, so fades, guards and levels settle. */
    private static final Mod SETTLED = f -> {
    };
    private static final int SETTLE_FRAMES = 600;

    private final EffectFrame frame = TestFrames.sober();

    private static Mod dt(float seconds) {
        return f -> TestFrames.frameSeconds(f, seconds);
    }

    private static Mod shaderStep(float seconds) {
        return f -> TestFrames.shaderStep(f, seconds);
    }

    private static Mod speed(float blocksPerSecond) {
        return f -> f.setView(512f, blocksPerSecond, 0f);
    }

    private static Mod settled() {
        return SETTLED;
    }

    /** {@code key} alone at {@code i}, one frame (or {@value #SETTLE_FRAMES} with {@link #settled()}), on {@link #t}. */
    private void packOnly(EffectKey key, float i, Mod... mods) {
        packOnly(key, i, 0, mods);
    }

    private void packOnly(EffectKey key, float i, int flags, Mod... mods) {
        for (EffectKey k : Effects.all()) {
            TestFrames.set(frame, k, 0f);
        }
        TestFrames.set(frame, key, i);
        TestFrames.flags(frame, flags);
        TestFrames.frameSeconds(frame, 1 / 60f);
        TestFrames.shaderStep(frame, 1 / 60f);
        frame.setView(512f, 0f, 0f);
        int frames = 1;
        for (Mod mod : mods) {
            mod.accept(frame);
            if (mod == SETTLED) {
                frames = SETTLE_FRAMES;
            }
        }
        for (int n = 0; n < frames; n++) {
            TestFrames.nextFrame(frame);
            UniformPacker.pack(frame, QualityMode.FULL, t);
        }
    }

    /** Runs the packer for 3 s of 60 fps frames with symmetry at 1, so its size levels settle. */
    private void settleLevels() {
        for (int n = 0; n < 180; n++) {
            packOnly(Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f);
        }
    }

    private float warp(int offset) {
        return get(UniformTarget.WARP, offset);
    }

    private PhaseClocks clocks() {
        return t.clocks();
    }

    private static float smoothstep(float e0, float e1, float x) {
        float s = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return s * s * (3 - 2 * s);
    }

    /** A phase difference in cycles wrapped to -0.5 to 0.5. */
    private static float wrapDelta(float d) {
        return d - (float) Math.floor(d + 0.5f);
    }

    @Test
    void driftingUsesR1Amplitudes() {
        packOnly(Effects.VISUAL_DRIFTING, 0.25f);
        assertEquals(0.006f, warp(DRIFT_AMP), 1e-6f);
        assertEquals(1f, warp(DRIFT_LEVEL));
        assertEquals(0f, warp(DRIFT_LARGE_MIX));
        // Ruling P4-R21: above 1 the large octave alone exceeds the row amplitude, so p90 on the floor reaches it.
        packOnly(Effects.VISUAL_DRIFTING, 0.5f);
        assertEquals(1.8f, warp(DRIFT_LARGE_MIX), 1e-6f);
        packOnly(Effects.VISUAL_DRIFTING, 1f);
        assertEquals(1.1f, warp(DRIFT_LARGE_MIX), 1e-6f);
        assertEquals(0.045f, warp(DRIFT_AMP), 1e-6f);
        assertEquals(4f, warp(DRIFT_LEVEL));
        assertEquals(1f, warp(USE_DEPTH));
        assertEquals(0.6f, warp(DRIFT_SMALL), 1e-6f);
        assertEquals(4f, warp(DRIFT_LARGE), 1e-6f);
        assertEquals(1f / 3.5f, clocks().rate(PhaseClocks.DRIFT), 1e-6f);
    }

    @Test
    void doubleVisionR1Levels() {
        packOnly(Effects.DOUBLE_VISION, 0.3f);
        assertEquals(0.008f, warp(DOUBLE_DIST), 1e-6f);
        packOnly(Effects.DOUBLE_VISION, 1f);
        assertEquals(0.05f, warp(DOUBLE_DIST), 1e-6f);
        assertEquals(Math.toRadians(12), warp(DOUBLE_ANGLE), 1e-4);
        assertEquals(0.5f, warp(DOUBLE_ALPHA), 1e-6f);
    }

    /** Ruling P4-R13 (library section 1): the packed level rows do not step at a band edge. */
    @Test
    void levelRowsDoNotStepAtBandEdges() {
        float[] edges = {0f, 0.25f, 1f / 3f, 0.5f, 2f / 3f, 0.75f};
        int[] offsets = {DRIFT_AMP, DRIFT_LEVEL, DOUBLE_DIST};
        EffectKey[] keys = {Effects.VISUAL_DRIFTING, Effects.VISUAL_DRIFTING, Effects.DOUBLE_VISION};
        float[] bounds = {0.02f * 0.02f * 1.01f, 1f * 0.02f * 1.01f, 0.03f * 0.02f * 1.01f};
        for (int r = 0; r < offsets.length; r++) {
            for (float edge : edges) {
                // A sober frame runs no pass and packs nothing, so the packed rows start above 0.
                for (float i = Math.max(0.0005f, edge - 0.002f); i <= edge + 0.002f; i += 0.0005f) {
                    packOnly(keys[r], i);
                    float before = warp(offsets[r]);
                    packOnly(keys[r], i + 0.001f);
                    float jump = Math.abs(warp(offsets[r]) - before);
                    assertTrue(jump <= bounds[r] + 1e-6f, keys[r].id() + " offset " + offsets[r] + " jumps " + jump + " at " + i);
                }
            }
        }
    }

    @Test
    void symmetryIsWorldTiling() {
        settleLevels();
        packOnly(Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f);
        assertEquals(2f, warp(SYM_TILE_LEVEL), 1e-6f);
        assertEquals(2f, warp(SYM_AXES), 1e-6f);
        assertEquals(1f, warp(USE_DEPTH));
    }

    @Test
    void symmetrySizeChangesOneLevelPerSecond() {
        packOnly(Effects.SYMMETRICAL_TEXTURE_REPETITION, 0.25f, dt(1f));
        packOnly(Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f, dt(0.5f));
        assertEquals(0.5f, warp(SYM_TILE_LEVEL), 1e-6f);
    }

    @Test
    void symmetryFadesWithMotion() {
        packOnly(Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f, speed(4.3f), settled());
        float walk = warp(SYM_AMOUNT);
        packOnly(Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f, speed(21.6f), settled());
        // Tile 1.0 at i = 1, period 2.
        assertEquals(0.95f * (1 - smoothstep(2f, 3f, 4.3f / 2f)), walk, 1e-3f);
        assertEquals(0f, warp(SYM_AMOUNT), 1e-6f);
    }

    @Test
    void symmetryFadesInOverTheRowTime() {
        // Fade-in 2 s at i = 1: after 1 s of frames the mix is half of 0.95.
        for (int n = 0; n < 60; n++) {
            packOnly(Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f);
        }
        assertEquals(0.95f * 0.5f, warp(SYM_AMOUNT), 1e-3f);
    }

    @Test
    void cubismCardsAreLarge() {
        packOnly(Effects.ENVIRONMENTAL_CUBISM, 0.25f);
        assertEquals(0.22f, warp(CUBE_SIZE), 1e-6f);
        // Ruling P4-R16: about 5 rows at every dose. The dose reads through rotation, tilt and gap.
        packOnly(Effects.ENVIRONMENTAL_CUBISM, 0.5f);
        assertEquals(0.20f, warp(CUBE_SIZE), 1e-6f);
        assertEquals(0.006f, warp(CUBE_GAP), 1e-6f);
        packOnly(Effects.ENVIRONMENTAL_CUBISM, 1f);
        assertEquals(0.18f, warp(CUBE_SIZE), 1e-6f);
        assertEquals(Math.toRadians(14), warp(CUBE_ROT), 1e-4);
        assertEquals(0.012f, warp(CUBE_GAP), 1e-6f);
    }

    @Test
    void orbismHasOwnGrid() {
        packOnly(Effects.ENVIRONMENTAL_ORBISM, 1f);
        assertEquals(0.055f, warp(ORB_SIZE), 1e-6f);
        assertEquals(0f, warp(CUBE_SIZE));
        assertEquals(0.006f / 0.055f, clocks().rate(PhaseClocks.ORB), 1e-6f);
    }

    @Test
    void cubismWobbleIsAClock() {
        packOnly(Effects.ENVIRONMENTAL_CUBISM, 1f);
        assertEquals(0.5f, clocks().rate(PhaseClocks.CUBE_WOBBLE), 1e-6f);
        float before = warp(CUBE_WOBBLE_PHASE);
        packOnly(Effects.ENVIRONMENTAL_CUBISM, 0.25f, shaderStep(1 / 60f));
        assertEquals(0.25f / 60f, wrapDelta(warp(CUBE_WOBBLE_PHASE) - before), 1e-6f);
    }

    @Test
    void vibrationCarriesFastPart() {
        packOnly(Effects.VIBRATING_VISION, 1f);
        assertEquals(0.006f, warp(VIBRATE), 1e-6f);
        assertEquals(2f, warp(VIBRATE_TAPS));
    }

    @Test
    void twistInRadians() {
        packOnly(Effects.VISUAL_TWISTING, 1f);
        assertEquals(Math.toRadians(60), warp(TWIST_AMOUNT), 1e-4);
        assertEquals(0.8f, warp(TWIST_RADIUS), 1e-6f);
    }

    @Test
    void objectAlterationBendsEdges() {
        packOnly(Effects.OBJECT_ALTERATION, 1f);
        assertEquals(0.06f, warp(BEND_AMOUNT), 1e-6f);
        // The bend uses the large drifting octave and its clock, also without drifting.
        assertEquals(4f, warp(DRIFT_LARGE), 1e-6f);
        assertTrue(clocks().rate(PhaseClocks.DRIFT) > 0f);
    }

    @Test
    void objectActivationBreathes() {
        packOnly(Effects.OBJECT_ACTIVATION, 0.5f, f -> TestFrames.crosshair(f, 10f), SETTLED);
        assertEquals(0.03f, warp(BREATHE_AMOUNT), 1e-6f);
        assertEquals(10f, warp(BREATHE_TARGET), 1e-4f);
        assertEquals(1f, warp(USE_DEPTH));
    }

    /** Ruling P4-R15 (3): without a crosshair sample the breathing stays off. */
    @Test
    void objectActivationWaitsForItsTarget() {
        packOnly(Effects.OBJECT_ACTIVATION, 1f, f -> TestFrames.crosshair(f, Float.NaN), SETTLED);
        assertEquals(0f, warp(BREATHE_AMOUNT));
    }

    /** Ruling P4-R15 (3): the breathing fades in over 0.3 s from its first target. */
    @Test
    void objectActivationFadesIn() {
        packOnly(Effects.OBJECT_ACTIVATION, 1f, f -> TestFrames.crosshair(f, 6f));
        assertEquals(0.06f * (1 / 60f) / 0.3f, warp(BREATHE_AMOUNT), 1e-6f);
        assertEquals(6f, warp(BREATHE_TARGET), 1e-6f);
    }

    @Test
    void depthPerceptionWarps() {
        packOnly(Effects.DEPTH_PERCEPTION_DISTORTIONS, 0.25f);
        assertEquals(0.006f, warp(DEPTH_WARP), 1e-6f);
        packOnly(Effects.DEPTH_PERCEPTION_DISTORTIONS, 0.5f);
        assertEquals(0.015f, warp(DEPTH_WARP), 1e-6f);
        packOnly(Effects.DEPTH_PERCEPTION_DISTORTIONS, 1f);
        assertEquals(0.035f, warp(DEPTH_WARP), 1e-6f);
        assertEquals(1f, warp(USE_DEPTH));
    }

    @Test
    void perspectiveAndFieldOfViewShareTheLensByMax() {
        packOnly(Effects.PERSPECTIVE_DISTORTIONS, 1f);
        assertEquals(0.60f, warp(NEAR_SCALE), 1e-6f);
        assertEquals(0.15f, warp(LENS_WARP), 1e-6f);
        packOnly(Effects.FIELD_OF_VIEW_ALTERATION, 0.5f);
        assertEquals(0.04f, warp(LENS_WARP), 1e-6f);
        TestFrames.set(frame, Effects.PERSPECTIVE_DISTORTIONS, 0.25f);
        TestFrames.set(frame, Effects.FIELD_OF_VIEW_ALTERATION, 1f);
        UniformPacker.pack(frame, QualityMode.FULL, t);
        assertEquals(0.08f, warp(LENS_WARP), 1e-6f);
    }

    @Test
    void heatFromBodilyTemperature() {
        packOnly(Effects.INCREASED_BODILY_TEMPERATURE, 0.5f);
        assertEquals(0.25f, warp(HEAT_AMOUNT), 1e-6f);
        packOnly(Effects.INCREASED_BODILY_TEMPERATURE, 1f);
        assertEquals(0.5f, warp(HEAT_AMOUNT), 1e-6f);
    }

    @Test
    void inWaterAddsFlow() {
        packOnly(Effects.VISUAL_DRIFTING, 0.5f, EffectFrame.FLAG_IN_WATER);
        assertTrue(warp(FLOW_AMOUNT) > 0f);
        packOnly(Effects.VISUAL_DRIFTING, 0.5f);
        assertEquals(0f, warp(FLOW_AMOUNT));
    }

    /** {@code PSClientConfig.visual.doHeatDistortion = false}: the heat term packs 0. */
    @Test
    void heatDistortionToggleOffPacksNoHeat() {
        try {
            WarpModules.configure(false, true);
            packOnly(Effects.INCREASED_BODILY_TEMPERATURE, 0.5f);
            assertEquals(0f, warp(HEAT_AMOUNT));
        } finally {
            WarpModules.configure(true, true);
        }
    }

    /** {@code PSClientConfig.visual.debugDisableUnderwaterDistortion = true}: the in-water flow term packs 0. */
    @Test
    void underwaterDistortionDebugSwitchPacksNoFlow() {
        try {
            WarpModules.configure(true, false);
            packOnly(Effects.VISUAL_DRIFTING, 0.5f, EffectFrame.FLAG_IN_WATER);
            assertEquals(0f, warp(FLOW_AMOUNT));
            assertEquals(0.012f, warp(DRIFT_AMP), 1e-6f);
        } finally {
            WarpModules.configure(true, true);
        }
    }

    @Tag("alloc")
    @Test
    void warpModulesDoNotAllocate() {
        EffectFrame f = TestFrames.sober();
        for (ShaderModule m : WarpModules.ALL) {
            TestFrames.set(f, m.key(), 0.7f);
        }
        TestFrames.flags(f, EffectFrame.FLAG_IN_WATER);
        f.setView(512f, 5.6f, 0.2f);
        AllocationProbe.assertNoAllocation("warp modules", () -> {
            TestFrames.nextFrame(f);
            UniformPacker.pack(f, QualityMode.FULL, t);
        }, 20_000, 100_000);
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
