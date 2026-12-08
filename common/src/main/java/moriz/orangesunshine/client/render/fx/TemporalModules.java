package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.ShaderModule;
import moriz.orangesunshine.effect.Effects;

/**
 * The F3 temporal pass ({@code os_temporal}) part of each screen effect, one module per effect (ruling P4-R9 C2). Task
 * 7 registers them with an empty {@code pack}, so the pass plan and the pass budget run. Tasks 8 to 11 write their
 * uniforms.
 */
public final class TemporalModules {
    /** Every module of this class, in registry order. Read only. */
    public static final ShaderModule[] ALL = {
        new FrameRateSuppression(),
        new ScenerySlicing(),
        new Tracers()
    };

    private TemporalModules() {
    }

    static final class FrameRateSuppression extends KeyedModule {
        FrameRateSuppression() {
            super(Effects.FRAME_RATE_SUPPRESSION, PassPlan.TEMPORAL);
        }
    }

    static final class ScenerySlicing extends KeyedModule {
        ScenerySlicing() {
            super(Effects.SCENERY_SLICING, PassPlan.TEMPORAL);
        }
    }

    static final class Tracers extends KeyedModule {
        Tracers() {
            super(Effects.TRACERS, PassPlan.TEMPORAL);
        }
    }
}
