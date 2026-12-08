package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.ShaderModule;
import moriz.orangesunshine.effect.Effects;

/**
 * The quarter-resolution chain (L1 to L4) part of each screen effect, one module per effect (ruling P4-R9 C2). Task 7
 * registers them with an empty {@code pack}, so the pass plan and the pass budget run. Tasks 8 to 11 write their
 * uniforms. After images set {@link PassPlan#AFTER} on this part.
 */
public final class LowResModules {
    /** Every module of this class, in registry order. Read only. */
    public static final ShaderModule[] ALL = {
        new AfterImages(),
        new Diffraction(),
        new TextureLiquidation(),
        new VisualAcuityEnhancement(),
        new VisualAcuitySuppression(),
        new VisualHaze(),
        new PupilDilation()
    };

    private LowResModules() {
    }

    static final class AfterImages extends KeyedModule {
        AfterImages() {
            super(Effects.AFTER_IMAGES, PassPlan.LOWRES | PassPlan.AFTER);
        }
    }

    static final class Diffraction extends KeyedModule {
        Diffraction() {
            super(Effects.DIFFRACTION, PassPlan.LOWRES);
        }
    }

    static final class TextureLiquidation extends KeyedModule {
        TextureLiquidation() {
            super(Effects.TEXTURE_LIQUIDATION, PassPlan.LOWRES);
        }
    }

    static final class VisualAcuityEnhancement extends KeyedModule {
        VisualAcuityEnhancement() {
            super(Effects.VISUAL_ACUITY_ENHANCEMENT, PassPlan.LOWRES);
        }
    }

    static final class VisualAcuitySuppression extends KeyedModule {
        VisualAcuitySuppression() {
            super(Effects.VISUAL_ACUITY_SUPPRESSION, PassPlan.LOWRES);
        }
    }

    static final class VisualHaze extends KeyedModule {
        VisualHaze() {
            super(Effects.VISUAL_HAZE, PassPlan.LOWRES);
        }
    }

    static final class PupilDilation extends KeyedModule {
        PupilDilation() {
            super(Effects.PUPIL_DILATION, PassPlan.LOWRES);
        }
    }
}
