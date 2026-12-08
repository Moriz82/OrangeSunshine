package moriz.orangesunshine.client.render.backend;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.render.fx.PhaseClocks;
import moriz.orangesunshine.client.render.fx.WorldVisibilityLimits;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import org.joml.Vector3f;

/**
 * Writes the std140 uniform blocks of a frame. Pure apart from {@code out}, and it does not allocate. Order: the
 * common fields, the {@code OsView} block when depth is planned, every active module, {@link WorldVisibilityLimits},
 * {@link PhotosensitivityLimits}, one {@link PhaseClocks#advanceAll} by the shader step, and last the phase fields.
 */
public final class UniformPacker {
    /** Modules the reduced pass runs (ruling P4-R9 C4). Depth and low-res terms stay off there. */
    private static final int REDUCED_MODULES = PassPlan.WARP | PassPlan.COMPOSITE | PassPlan.TEMPORAL;
    /** Seeds are sent as floats. 24 bits are exact in a float. */
    private static final int SEED_MASK = 0xFFFFFF;

    /** Block and byte offset of the phase field of each clock, -1 for a clock without a field. */
    private static final int[] PHASE_BLOCK = new int[PhaseClocks.COUNT];
    private static final int[] PHASE_OFFSET = new int[PhaseClocks.COUNT];

    static {
        phaseField(PhaseClocks.DRIFT, UniformTarget.WARP, UberLayout.Warp.DRIFT_PHASE);
        phaseField(PhaseClocks.CUBE_WOBBLE, UniformTarget.WARP, UberLayout.Warp.CUBE_WOBBLE_PHASE);
        phaseField(PhaseClocks.ORB, UniformTarget.WARP, UberLayout.Warp.ORB_OFFSET);
        phaseField(PhaseClocks.SHIFT, UniformTarget.COMPOSITE, UberLayout.Composite.SHIFT_PHASE);
        phaseField(PhaseClocks.GEO, UniformTarget.COMPOSITE, UberLayout.Composite.GEO_PHASE);
        phaseField(PhaseClocks.GEO_ANGLE, UniformTarget.COMPOSITE, UberLayout.Composite.GEO_ANGLE);
        phaseField(PhaseClocks.GEO_HUE, UniformTarget.COMPOSITE, UberLayout.Composite.GEO_HUE_PHASE);
        phaseField(PhaseClocks.PATTERN_MORPH, UniformTarget.COMPOSITE, UberLayout.Composite.PATTERN_MORPH_PHASE);
        phaseField(PhaseClocks.RECURSION, UniformTarget.COMPOSITE, UberLayout.Composite.RECURSION_PHASE);
        phaseField(PhaseClocks.TUNNEL, UniformTarget.COMPOSITE, UberLayout.Composite.TUNNEL_PHASE);
        phaseField(PhaseClocks.TUNNEL_ANGLE, UniformTarget.COMPOSITE, UberLayout.Composite.TUNNEL_ANGLE);
        phaseField(PhaseClocks.BT_HUE, UniformTarget.COMPOSITE, UberLayout.Composite.BT_HUE);
        phaseField(PhaseClocks.HEART, -1, -1);
    }

    private UniformPacker() {
    }

    private static void phaseField(int clock, int block, int offset) {
        PHASE_BLOCK[clock] = block;
        PHASE_OFFSET[clock] = offset;
    }

    /** Packs with {@code photosensitivitySafe = true}, the config default. */
    public static void pack(EffectFrame f, QualityMode mode, UniformTarget out) {
        pack(f, mode, true, out);
    }

    /**
     * Packs the blocks the plan of {@code f} uses. A sober frame, {@code OFF} and an empty plan write nothing, so no
     * upload follows. A module is active while its intensity is above 0, and the breakthrough module also while the
     * director is not IDLE (ruling P4-R9 N25).
     */
    public static void pack(EffectFrame f, QualityMode mode, boolean photosensitivitySafe, UniformTarget out) {
        pack(f, mode, photosensitivitySafe, out, ShaderModules.all());
    }

    /**
     * {@link #pack} with the module list given, for the order tests. A sober frame empties the plan of {@code out}
     * and writes no buffer (Task 4 review Minor 1).
     */
    static void pack(EffectFrame f, QualityMode mode, boolean photosensitivitySafe, UniformTarget out,
            ShaderModule[] modules) {
        if (f.isSober()) {
            out.plan.set(0);
            return;
        }
        PassPlan plan = out.plan;
        PassPlanner.plan(f, mode, plan);
        int mask = plan.mask();
        if (mask == 0) {
            return;
        }
        out.clearAll();
        boolean reduced = (mask & PassPlan.REDUCED) != 0;
        boolean warp = reduced || (mask & PassPlan.WARP) != 0;
        boolean composite = reduced || (mask & PassPlan.COMPOSITE) != 0;
        boolean temporal = reduced || (mask & PassPlan.TEMPORAL) != 0;
        boolean depth = (mask & PassPlan.DEPTH) != 0;

        float time = f.timeSeconds();
        float invWidth = 1f / f.width();
        float invHeight = 1f / f.height();
        float seed = f.seed() & SEED_MASK;
        if (warp) {
            int b = UniformTarget.WARP;
            out.set(b, UberLayout.Warp.TIME, time);
            out.set(b, UberLayout.Warp.INV_WIDTH, invWidth);
            out.set(b, UberLayout.Warp.INV_HEIGHT, invHeight);
            out.set(b, UberLayout.Warp.SEED, seed);
            if (depth) {
                out.set(b, UberLayout.Warp.USE_DEPTH, 1f);
            }
        }
        if (composite) {
            int b = UniformTarget.COMPOSITE;
            out.set(b, UberLayout.Composite.TIME, time);
            out.set(b, UberLayout.Composite.INV_WIDTH, invWidth);
            out.set(b, UberLayout.Composite.INV_HEIGHT, invHeight);
            out.set(b, UberLayout.Composite.SEED, seed);
            out.set(b, UberLayout.Composite.WORLD_VIS, f.worldVis());
            if (depth) {
                out.set(b, UberLayout.Composite.USE_DEPTH, 1f);
            }
        }
        if (temporal) {
            int b = UniformTarget.TEMPORAL;
            out.set(b, UberLayout.Temporal.TIME, time);
            out.set(b, UberLayout.Temporal.INV_WIDTH, invWidth);
            out.set(b, UberLayout.Temporal.INV_HEIGHT, invHeight);
            out.set(b, UberLayout.Temporal.SEED, seed);
        }
        if (depth) {
            int b = UniformTarget.VIEW;
            out.setMatrix(b, UberLayout.View.VIEW_PROJ, f.viewProj());
            out.setMatrix(b, UberLayout.View.INV_VIEW_PROJ, f.invViewProj());
            Vector3f camera = f.cameraPosFrac();
            out.set(b, UberLayout.View.CAMERA_POS_FRAC, camera.x);
            out.set(b, UberLayout.View.CAMERA_POS_FRAC + 4, camera.y);
            out.set(b, UberLayout.View.CAMERA_POS_FRAC + 8, camera.z);
            out.set(b, UberLayout.View.FAR_PLANE, f.farPlane());
        }

        int filter = reduced ? REDUCED_MODULES : mask;
        boolean director = PassPlanner.directorActive(f);
        for (int k = 0; k < modules.length; k++) {
            ShaderModule module = modules[k];
            if ((module.passMask() & filter) == 0) {
                continue;
            }
            EffectKey key = module.key();
            float i = f.get(key);
            if (i > 0f || (director && key == Effects.BREAKTHROUGH)) {
                module.pack(i, f, out);
            }
        }

        WorldVisibilityLimits.apply(f, out);
        PhotosensitivityLimits.apply(f, photosensitivitySafe, out);
        PhaseClocks clocks = out.clocks();
        if (f.timeFixed()) {
            clocks.setAllAt(f.timeSeconds());
        } else {
            clocks.advanceAll(f.shaderStepSeconds());
        }
        for (int clock = 0; clock < PhaseClocks.COUNT; clock++) {
            int block = PHASE_BLOCK[clock];
            if (block < 0 || !clocks.wasRequested(clock) || !(block == UniformTarget.WARP ? warp : composite)) {
                continue;
            }
            float phase = clocks.phase(clock);
            if (clock == PhaseClocks.ORB) {
                // The clock counts orbism cells. OrbOffset is in h, wrapped to one cell (library section 3).
                phase *= out.get(UniformTarget.WARP, UberLayout.Warp.ORB_SIZE);
            }
            out.set(block, PHASE_OFFSET[clock], phase);
        }
    }
}
