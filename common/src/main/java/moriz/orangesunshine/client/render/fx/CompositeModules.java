package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.ShaderModule;
import moriz.orangesunshine.effect.Effects;

/**
 * The F2 composite pass ({@code os_composite}) part of each screen effect, one module per effect (ruling P4-R9 C2).
 * Task 7 registers them with an empty {@code pack}, so the pass plan and the pass budget run. Tasks 8 to 11 write
 * their uniforms. A key without a warp part sets {@link PassPlan#DEPTH} on this part. Colour that belongs to a surface
 * (colour shifting, patterning, geometry from level 5) is drawn in F1, so its modules are in {@link WarpModules}
 * (ruling P4-R20). {@code visual/breakthrough} gets its modules in Task 15b.
 */
public final class CompositeModules {
    /** Every module of this class, in registry order. Read only. */
    public static final ShaderModule[] ALL = {
        new AfterImages(),
        new BrightnessAlteration(),
        new ChromaticAberration(),
        new ColourEnhancement(),
        new ColourReplacement(),
        new ColourSuppression(),
        new ColourTinting(),
        new Diffraction(),
        new FieldOfViewAlteration(),
        new Geometry(),
        new InternalHallucination(),
        new Machinescapes(),
        new Magnification(),
        new PerspectiveDistortions(),
        new Recursion(),
        new TextureLiquidation(),
        new VisualAcuityEnhancement(),
        new VisualAcuitySuppression(),
        new VisualDisconnection(),
        new VisualHaze(),
        new Sedation(),
        new IncreasedHeartRate(),
        new PupilDilation(),
        new Seizure(),
        new Synaesthesia()
    };

    private CompositeModules() {
    }

    static final class AfterImages extends KeyedModule {
        AfterImages() {
            super(Effects.AFTER_IMAGES, PassPlan.COMPOSITE);
        }
    }

    static final class BrightnessAlteration extends KeyedModule {
        BrightnessAlteration() {
            super(Effects.BRIGHTNESS_ALTERATION, PassPlan.COMPOSITE);
        }
    }

    static final class ChromaticAberration extends KeyedModule {
        ChromaticAberration() {
            super(Effects.CHROMATIC_ABERRATION, PassPlan.COMPOSITE);
        }
    }

    static final class ColourEnhancement extends KeyedModule {
        ColourEnhancement() {
            super(Effects.COLOUR_ENHANCEMENT, PassPlan.COMPOSITE);
        }
    }

    static final class ColourReplacement extends KeyedModule {
        ColourReplacement() {
            super(Effects.COLOUR_REPLACEMENT, PassPlan.COMPOSITE);
        }
    }

    static final class ColourSuppression extends KeyedModule {
        ColourSuppression() {
            super(Effects.COLOUR_SUPPRESSION, PassPlan.COMPOSITE);
        }
    }

    static final class ColourTinting extends KeyedModule {
        ColourTinting() {
            super(Effects.COLOUR_TINTING, PassPlan.COMPOSITE);
        }
    }

    static final class Diffraction extends KeyedModule {
        Diffraction() {
            super(Effects.DIFFRACTION, PassPlan.COMPOSITE);
        }
    }

    static final class FieldOfViewAlteration extends KeyedModule {
        FieldOfViewAlteration() {
            super(Effects.FIELD_OF_VIEW_ALTERATION, PassPlan.COMPOSITE);
        }
    }

    /** The screen form (levels 1 to 4), the white-out and the tunnel mode. The world form is in {@link WarpModules}. */
    static final class Geometry extends KeyedModule {
        Geometry() {
            super(Effects.GEOMETRY, PassPlan.COMPOSITE | PassPlan.DEPTH);
        }
    }

    static final class InternalHallucination extends KeyedModule {
        InternalHallucination() {
            super(Effects.INTERNAL_HALLUCINATION, PassPlan.COMPOSITE);
        }
    }

    /** The mechanical share of the screen geometry (levels 1 to 4). Task 9 fills it in. */
    static final class Machinescapes extends KeyedModule {
        Machinescapes() {
            super(Effects.MACHINESCAPES, PassPlan.COMPOSITE | PassPlan.DEPTH);
        }
    }

    static final class Magnification extends KeyedModule {
        Magnification() {
            super(Effects.MAGNIFICATION, PassPlan.COMPOSITE);
        }
    }

    static final class PerspectiveDistortions extends KeyedModule {
        PerspectiveDistortions() {
            super(Effects.PERSPECTIVE_DISTORTIONS, PassPlan.COMPOSITE);
        }
    }

    static final class Recursion extends KeyedModule {
        Recursion() {
            super(Effects.RECURSION, PassPlan.COMPOSITE);
        }
    }

    static final class TextureLiquidation extends KeyedModule {
        TextureLiquidation() {
            super(Effects.TEXTURE_LIQUIDATION, PassPlan.COMPOSITE | PassPlan.DEPTH);
        }
    }

    static final class VisualAcuityEnhancement extends KeyedModule {
        VisualAcuityEnhancement() {
            super(Effects.VISUAL_ACUITY_ENHANCEMENT, PassPlan.COMPOSITE);
        }
    }

    static final class VisualAcuitySuppression extends KeyedModule {
        VisualAcuitySuppression() {
            super(Effects.VISUAL_ACUITY_SUPPRESSION, PassPlan.COMPOSITE | PassPlan.DEPTH);
        }
    }

    static final class VisualDisconnection extends KeyedModule {
        VisualDisconnection() {
            super(Effects.VISUAL_DISCONNECTION, PassPlan.COMPOSITE);
        }
    }

    static final class VisualHaze extends KeyedModule {
        VisualHaze() {
            super(Effects.VISUAL_HAZE, PassPlan.COMPOSITE | PassPlan.DEPTH);
        }
    }

    static final class Sedation extends KeyedModule {
        Sedation() {
            super(Effects.SEDATION, PassPlan.COMPOSITE);
        }
    }

    static final class IncreasedHeartRate extends KeyedModule {
        IncreasedHeartRate() {
            super(Effects.INCREASED_HEART_RATE, PassPlan.COMPOSITE);
        }
    }

    static final class PupilDilation extends KeyedModule {
        PupilDilation() {
            super(Effects.PUPIL_DILATION, PassPlan.COMPOSITE);
        }
    }

    static final class Seizure extends KeyedModule {
        Seizure() {
            super(Effects.SEIZURE, PassPlan.COMPOSITE);
        }
    }

    static final class Synaesthesia extends KeyedModule {
        Synaesthesia() {
            super(Effects.SYNAESTHESIA, PassPlan.COMPOSITE);
        }
    }
}
