package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.ShaderModule;
import moriz.orangesunshine.effect.Effects;

/**
 * The F1 warp pass ({@code os_warp}) part of each screen effect, one module per effect (ruling P4-R9 C2). Task 7
 * registers them with an empty {@code pack}, so the pass plan and the pass budget run. Tasks 8 to 11 write their
 * uniforms. A depth term sets {@link PassPlan#DEPTH} on this part. {@code visual/breakthrough} gets its modules in
 * Task 15b.
 */
public final class WarpModules {
    /** Every module of this class, in registry order. Read only. */
    public static final ShaderModule[] ALL = {
        new DepthPerceptionDistortions(),
        new DoubleVision(),
        new EnvironmentalCubism(),
        new EnvironmentalOrbism(),
        new FieldOfViewAlteration(),
        new ObjectActivation(),
        new ObjectAlteration(),
        new PerspectiveDistortions(),
        new SymmetricalTextureRepetition(),
        new VibratingVision(),
        new VisualDrifting(),
        new VisualTwisting(),
        new IncreasedBodilyTemperature()
    };

    private WarpModules() {
    }

    static final class DepthPerceptionDistortions extends KeyedModule {
        DepthPerceptionDistortions() {
            super(Effects.DEPTH_PERCEPTION_DISTORTIONS, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    static final class DoubleVision extends KeyedModule {
        DoubleVision() {
            super(Effects.DOUBLE_VISION, PassPlan.WARP);
        }
    }

    static final class EnvironmentalCubism extends KeyedModule {
        EnvironmentalCubism() {
            super(Effects.ENVIRONMENTAL_CUBISM, PassPlan.WARP);
        }
    }

    static final class EnvironmentalOrbism extends KeyedModule {
        EnvironmentalOrbism() {
            super(Effects.ENVIRONMENTAL_ORBISM, PassPlan.WARP);
        }
    }

    static final class FieldOfViewAlteration extends KeyedModule {
        FieldOfViewAlteration() {
            super(Effects.FIELD_OF_VIEW_ALTERATION, PassPlan.WARP);
        }
    }

    static final class ObjectActivation extends KeyedModule {
        ObjectActivation() {
            super(Effects.OBJECT_ACTIVATION, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    static final class ObjectAlteration extends KeyedModule {
        ObjectAlteration() {
            super(Effects.OBJECT_ALTERATION, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    static final class PerspectiveDistortions extends KeyedModule {
        PerspectiveDistortions() {
            super(Effects.PERSPECTIVE_DISTORTIONS, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    static final class SymmetricalTextureRepetition extends KeyedModule {
        SymmetricalTextureRepetition() {
            super(Effects.SYMMETRICAL_TEXTURE_REPETITION, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    static final class VibratingVision extends KeyedModule {
        VibratingVision() {
            super(Effects.VIBRATING_VISION, PassPlan.WARP);
        }
    }

    static final class VisualDrifting extends KeyedModule {
        VisualDrifting() {
            super(Effects.VISUAL_DRIFTING, PassPlan.WARP | PassPlan.DEPTH);
        }
    }

    static final class VisualTwisting extends KeyedModule {
        VisualTwisting() {
            super(Effects.VISUAL_TWISTING, PassPlan.WARP);
        }
    }

    static final class IncreasedBodilyTemperature extends KeyedModule {
        IncreasedBodilyTemperature() {
            super(Effects.INCREASED_BODILY_TEMPERATURE, PassPlan.WARP);
        }
    }
}
