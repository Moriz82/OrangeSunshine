package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.ShaderModule;
import moriz.orangesunshine.client.render.backend.UberLayout.Warp;
import moriz.orangesunshine.client.render.backend.UniformTarget;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.Levels;

/**
 * The F1 warp pass ({@code os_warp}) part of each screen effect, one module per effect (ruling P4-R9 C2). Every value
 * comes from library section 4.1 through {@link Levels#tune}, world-anchored sizes through {@link Levels#sizeLevel}
 * and {@link SizeLevels}, intensity-dependent rates through {@link PhaseClocks}. Lengths named (h) in the library are
 * written in h: the shader scales x by {@code 1 / aspect}. A depth term sets {@link PassPlan#DEPTH} on its module.
 * Colour that belongs to a surface is drawn at the end of F1 (ruling P4-R20): its modules are here and write the
 * {@code OsComposite} fields. {@code visual/breakthrough} gets its modules in Task 15b. No {@code pack} allocates.
 */
public final class WarpModules {
    /** Every module of this class, in registry order. Read only. */
    public static final ShaderModule[] ALL = {
        new ColourShifting(),
        new DepthPerceptionDistortions(),
        new DoubleVision(),
        new EnvironmentalCubism(),
        new EnvironmentalOrbism(),
        new EnvironmentalPatterning(),
        new FieldOfViewAlteration(),
        new Geometry(),
        new Machinescapes(),
        new ObjectActivation(),
        new ObjectAlteration(),
        new PerspectiveDistortions(),
        new SymmetricalTextureRepetition(),
        new VibratingVision(),
        new VisualDisconnection(),
        new VisualDrifting(),
        new VisualTwisting(),
        new IncreasedBodilyTemperature(),
        new TemperatureRegulationSuppression()
    };

    private static final int W = UniformTarget.WARP;
    /** Symmetry tile size in blocks at size level 0, 1 and 2 (library section 4.1: 1.5 / 1.25 / 1.0). */
    static final float[] SYM_TILES = {1.5f, 1.25f, 1.0f};
    /** Drifting amplitude in h at wiki level 1 to 4 (library section 4.1, a level row). */
    static final float[] DRIFT_AMPS = {0.006f, 0.012f, 0.025f, 0.045f};
    /**
     * The large drifting octave at wiki level 1 to 4 (library section 4.1, a level row). Above 1 it raises the amplitude
     * of that octave (ruling P4-R21), so the move on the floor reaches the listed amplitude.
     */
    static final float[] DRIFT_LARGE_MIXES = {0f, 1.8f, 1.3f, 1.1f};
    /** Double-vision distance in h at wiki level 1 to 3 (library section 4.1, a level row). */
    static final float[] DOUBLE_DISTS = {0.008f, 0.02f, 0.05f};
    /** The drifting wiki level as a level row: the coverage blends with it (library section 4.1). */
    static final float[] DRIFT_LEVELS = {1f, 2f, 3f, 4f};
    /** Drifting octaves in blocks (library section 4.2: 100 cells of 0.6 and 15 cells of 4 over the 60-block wrap). */
    static final float DRIFT_SMALL = 0.6f;
    static final float DRIFT_LARGE = 4f;
    /** The object-alteration bend period, the middle of the R1 "3 to 5 s". */
    static final float BEND_PERIOD = 4f;

    private static volatile boolean heatDistortion = true;
    private static volatile boolean underwaterDistortion = true;

    private WarpModules() {
    }

    /**
     * The config switches of the warp terms ({@code PSClientConfig.visual}): {@code doHeatDistortion}, and for the
     * underwater flow and wobble {@code doWaterDistortion} without {@code debugDisableUnderwaterDistortion} (ruling
     * P4-R15, 5). A switched-off term packs 0. The client sets them each frame.
     */
    public static void configure(boolean heat, boolean underwater) {
        heatDistortion = heat;
        underwaterDistortion = underwater;
    }

    private static float tune(float i, float v25, float v50, float v100) {
        return Levels.tune(i, v25, v50, v100, true);
    }

    private static float shape(float i, float v25, float v50, float v100) {
        return Levels.tune(i, v25, v50, v100, false);
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    /** World-anchored hue shift, drawn at the end of F1 (ruling P4-R20). It writes {@code OsComposite}. Task 9 fills it in. */
    static final class ColourShifting extends KeyedModule {
        ColourShifting() {
            super(Effects.COLOUR_SHIFTING, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    static final class DepthPerceptionDistortions extends KeyedModule {
        DepthPerceptionDistortions() {
            super(Effects.DEPTH_PERCEPTION_DISTORTIONS, PassPlan.WARP | PassPlan.DEPTH);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.set(W, Warp.DEPTH_WARP, tune(i, 0.006f, 0.015f, 0.035f));
        }
    }

    static final class DoubleVision extends KeyedModule {
        DoubleVision() {
            super(Effects.DOUBLE_VISION, PassPlan.WARP);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.set(W, Warp.DOUBLE_ALPHA, tune(i, 0.38f, 0.45f, 0.50f));
            out.set(W, Warp.DOUBLE_DIST, Levels.levelRow(i, DOUBLE_DISTS));
            out.set(W, Warp.DOUBLE_ANGLE, radians(shape(i, 8f, 10f, 12f)));
        }
    }

    static final class EnvironmentalCubism extends KeyedModule {
        EnvironmentalCubism() {
            super(Effects.ENVIRONMENTAL_CUBISM, PassPlan.WARP);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.set(W, Warp.CUBISM_AMOUNT, tune(i, 1f, 1f, 1f));
            out.set(W, Warp.CUBE_SIZE, shape(i, 0.22f, 0.20f, 0.18f));
            out.set(W, Warp.CUBE_ROT, radians(tune(i, 3f, 7f, 14f)));
            out.set(W, Warp.CUBE_TILT, tune(i, 0.03f, 0.06f, 0.12f));
            out.set(W, Warp.CUBE_OFFSET, tune(i, 0.005f, 0.012f, 0.025f));
            out.set(W, Warp.CUBE_GAP, tune(i, 0.003f, 0.006f, 0.012f));
            out.set(W, Warp.CUBE_SHADE, tune(i, 0.03f, 0.05f, 0.08f));
            out.clocks().request(PhaseClocks.CUBE_WOBBLE, shape(i, 0.25f, 0.375f, 0.5f));
        }
    }

    static final class EnvironmentalOrbism extends KeyedModule {
        EnvironmentalOrbism() {
            super(Effects.ENVIRONMENTAL_ORBISM, PassPlan.WARP);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            float size = shape(i, 0.08f, 0.07f, 0.055f);
            out.set(W, Warp.ORB_AMOUNT, tune(i, 0.12f, 0.25f, 0.45f));
            out.set(W, Warp.ORB_SIZE, size);
            out.set(W, Warp.ORB_RIM, tune(i, 0.05f, 0.10f, 0.18f));
            // The clock counts cells: the drift in h per second over the cell size.
            out.clocks().request(PhaseClocks.ORB, tune(i, 0.002f, 0.004f, 0.006f) / size);
        }
    }

    /** World-anchored patterning, drawn at the end of F1 (ruling P4-R20). It writes {@code OsComposite}. Task 9 fills it in. */
    static final class EnvironmentalPatterning extends KeyedModule {
        EnvironmentalPatterning() {
            super(Effects.ENVIRONMENTAL_PATTERNING, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    /** The lens part. Task 9 adds the radial blur and the vignette. */
    static final class FieldOfViewAlteration extends KeyedModule {
        FieldOfViewAlteration() {
            super(Effects.FIELD_OF_VIEW_ALTERATION, PassPlan.WARP);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.max(W, Warp.LENS_WARP, tune(i, 0.02f, 0.04f, 0.08f));
        }
    }

    /** The world form of geometry (level 5 and up), drawn at the end of F1 (ruling P4-R20). Task 9 fills it in. */
    static final class Geometry extends KeyedModule {
        Geometry() {
            super(Effects.GEOMETRY, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    /** The mechanical share of the world geometry (ruling P4-R19). Task 9 fills it in. */
    static final class Machinescapes extends KeyedModule {
        Machinescapes() {
            super(Effects.MACHINESCAPES, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    /** Block breathing about the crosshair target. Task 12 adds the entity part. */
    static final class ObjectActivation extends KeyedModule {
        ObjectActivation() {
            super(Effects.OBJECT_ACTIVATION, PassPlan.WARP | PassPlan.DEPTH);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            BreatheTarget target = out.breatheTarget();
            target.step(f.crosshairDistance(), f.frameSeconds(), f.frameIndex());
            out.set(W, Warp.BREATHE_AMOUNT, tune(i, 0.015f, 0.03f, 0.06f) * target.fade());
            out.set(W, Warp.BREATHE_TARGET, target.target());
        }
    }

    /**
     * The edge bend of blocks: the large world-anchored drifting octave, so it writes that octave's size and requests
     * the drifting clock (combined by the largest rate). Task 12 adds the entity stretch.
     */
    static final class ObjectAlteration extends KeyedModule {
        ObjectAlteration() {
            super(Effects.OBJECT_ALTERATION, PassPlan.WARP | PassPlan.DEPTH);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.set(W, Warp.BEND_AMOUNT, tune(i, 0.015f, 0.03f, 0.06f));
            out.set(W, Warp.DRIFT_LARGE, DRIFT_LARGE);
            out.clocks().request(PhaseClocks.DRIFT, 1f / BEND_PERIOD);
        }
    }

    /** The near-object scale and the lens. Task 9 adds the edge radial blur, Task 13 the FOV swing. */
    static final class PerspectiveDistortions extends KeyedModule {
        PerspectiveDistortions() {
            super(Effects.PERSPECTIVE_DISTORTIONS, PassPlan.WARP | PassPlan.DEPTH);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.set(W, Warp.NEAR_SCALE, tune(i, 0.10f, 0.25f, 0.60f));
            out.max(W, Warp.LENS_WARP, tune(i, 0.04f, 0.08f, 0.15f));
        }
    }

    /**
     * World-plane mirror tiling (library section 4.2). The tile size is a rate-limited size level, the second axis a
     * rate-limited cross-fade, and the mix fades in over the row's time and fades with camera motion
     * ({@link WorldAnchorGuard}, period twice the smaller tile of the cross-fade).
     */
    static final class SymmetricalTextureRepetition extends KeyedModule {
        SymmetricalTextureRepetition() {
            super(Effects.SYMMETRICAL_TEXTURE_REPETITION, PassPlan.WARP | PassPlan.DEPTH);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            float dt = f.frameSeconds();
            SizeLevels levels = out.sizeLevels();
            float tileLevel = levels.step(SizeLevels.SYM_TILE, Levels.sizeLevel(i), dt);
            float secondAxis = levels.step(SizeLevels.SYM_AXES, shape(i, 1f, 2f, 2f) - 1f, dt);
            float fade = levels.fadeIn(SizeLevels.SYM_FADE, shape(i, 3f, 2.5f, 2f), dt, f.frameIndex());
            float smallerTile = SYM_TILES[Math.min(SYM_TILES.length - 1, (int) Math.ceil(tileLevel))];
            float guard = out.guard().factor(f, 2f * smallerTile, WorldAnchorGuard.SYMMETRY);
            out.set(W, Warp.SYM_AMOUNT, tune(i, 0.35f, 0.65f, 0.95f) * fade * guard);
            out.set(W, Warp.SYM_TILE_LEVEL, tileLevel);
            out.set(W, Warp.SYM_AXES, 1f + secondAxis);
        }
    }

    /** The fast part of the shake. Task 13 adds the camera tremble. */
    static final class VibratingVision extends KeyedModule {
        VibratingVision() {
            super(Effects.VIBRATING_VISION, PassPlan.WARP);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.max(W, Warp.VIBRATE, tune(i, 0.0015f, 0.003f, 0.006f));
            out.set(W, Warp.VIBRATE_TAPS, shape(i, 1f, 2f, 2f));
        }
    }

    /** The slight recession of the view (ruling P4-R19). Task 9 fills it in. */
    static final class VisualDisconnection extends KeyedModule {
        VisualDisconnection() {
            super(Effects.VISUAL_DISCONNECTION, PassPlan.WARP);
        }
    }

    /**
     * Two world-anchored octaves of flow noise. The amplitude and the coverage are level rows (blended at band starts,
     * ruling P4-R13), the large
     * octave fades in across level 2, and under water (unless switched off) the flow map adds the same amplitude.
     */
    static final class VisualDrifting extends KeyedModule {
        VisualDrifting() {
            super(Effects.VISUAL_DRIFTING, PassPlan.WARP | PassPlan.DEPTH);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            float amp = Levels.levelRow(i, DRIFT_AMPS);
            out.set(W, Warp.DRIFT_AMP, amp);
            out.set(W, Warp.DRIFT_LEVEL, Levels.levelRow(i, DRIFT_LEVELS));
            out.set(W, Warp.DRIFT_SMALL, DRIFT_SMALL);
            out.set(W, Warp.DRIFT_LARGE, DRIFT_LARGE);
            out.set(W, Warp.DRIFT_LARGE_MIX, Levels.levelRow(i, DRIFT_LARGE_MIXES));
            out.clocks().request(PhaseClocks.DRIFT, 1f / shape(i, 5f, 4.5f, 3.5f));
            if ((f.flags() & EffectFrame.FLAG_IN_WATER) != 0 && underwaterDistortion) {
                out.set(W, Warp.FLOW_AMOUNT, amp);
            }
        }
    }

    static final class VisualTwisting extends KeyedModule {
        VisualTwisting() {
            super(Effects.VISUAL_TWISTING, PassPlan.WARP);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            out.maxAbs(W, Warp.TWIST_AMOUNT, radians(tune(i, 10f, 25f, 60f)));
            out.max(W, Warp.TWIST_RADIUS, shape(i, 0.6f, 0.7f, 0.8f));
        }
    }

    /** Psychedelicraft heat shimmer, softened to HeatAmount 0.5i (library section 6, ruling P4-R16). */
    static final class IncreasedBodilyTemperature extends KeyedModule {
        IncreasedBodilyTemperature() {
            super(Effects.INCREASED_BODILY_TEMPERATURE, PassPlan.WARP);
        }

        @Override
        public void pack(float i, EffectFrame f, UniformTarget out) {
            if (heatDistortion) {
                out.set(W, Warp.HEAT_AMOUNT, 0.5f * i);
            }
        }
    }

    /** The heat shimmer of the warm phase (rulings P4-R18 and P4-R20). Task 13 fills it in. */
    static final class TemperatureRegulationSuppression extends KeyedModule {
        TemperatureRegulationSuppression() {
            super(Effects.TEMPERATURE_REGULATION_SUPPRESSION, PassPlan.WARP);
        }
    }
}
