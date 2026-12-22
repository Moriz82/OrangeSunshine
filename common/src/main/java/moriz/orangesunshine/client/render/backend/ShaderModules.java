package moriz.orangesunshine.client.render.backend;

import moriz.orangesunshine.client.render.fx.CompositeModules;
import moriz.orangesunshine.client.render.fx.LowResModules;
import moriz.orangesunshine.client.render.fx.TemporalModules;
import moriz.orangesunshine.client.render.fx.WarpModules;
import static moriz.orangesunshine.client.render.backend.PassPlan.AFTER;
import static moriz.orangesunshine.client.render.backend.PassPlan.COMPOSITE;
import static moriz.orangesunshine.client.render.backend.PassPlan.DEPTH;
import static moriz.orangesunshine.client.render.backend.PassPlan.LOWRES;
import static moriz.orangesunshine.client.render.backend.PassPlan.TEMPORAL;
import static moriz.orangesunshine.client.render.backend.PassPlan.WARP;

import java.util.ArrayList;
import java.util.List;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;

/**
 * The static pass-mask table of every effect key and the flat registry of shader modules. The table comes from the
 * Pass and Uniforms columns of {@code docs/effect-library.md} section 4 and the physical and cognitive tables:
 * {@code F1} is {@code WARP}, {@code F2} {@code COMPOSITE}, {@code F3} {@code TEMPORAL}, {@code L} {@code LOWRES},
 * {@code DEPTH} where the row uses {@code UseDepth} or {@code V.*}, {@code AFTER} for after images, 0 for CPU-only
 * rows. {@code PassPlannerTest.passMasksFollowLibrary} keeps it equal to the library.
 */
public final class ShaderModules {
    private static final int[] MASKS = new int[Effects.COUNT];
    /**
     * Every module: one per screen pass class of a key (Task 7 registers them with an empty {@code pack}, Tasks 8 to
     * 11 fill them in, Task 15b adds {@code visual/breakthrough}). One flat array, looped by index, so packing does
     * not allocate.
     */
    private static final ShaderModule[] ALL = concat(WarpModules.ALL, CompositeModules.ALL, LowResModules.ALL,
            TemporalModules.ALL);

    static {
        mask(Effects.AFTER_IMAGES, LOWRES | COMPOSITE | AFTER);
        mask(Effects.BREAKTHROUGH, WARP | COMPOSITE | DEPTH);
        mask(Effects.BRIGHTNESS_ALTERATION, COMPOSITE);
        mask(Effects.CHROMATIC_ABERRATION, COMPOSITE);
        mask(Effects.COLOUR_ENHANCEMENT, COMPOSITE);
        mask(Effects.COLOUR_REPLACEMENT, COMPOSITE);
        mask(Effects.COLOUR_SHIFTING, WARP | DEPTH);
        mask(Effects.COLOUR_SUPPRESSION, COMPOSITE);
        mask(Effects.COLOUR_TINTING, COMPOSITE);
        mask(Effects.DEPTH_PERCEPTION_DISTORTIONS, WARP | DEPTH);
        mask(Effects.DIFFRACTION, LOWRES | COMPOSITE);
        mask(Effects.DOUBLE_VISION, WARP);
        mask(Effects.ENVIRONMENTAL_CUBISM, WARP);
        mask(Effects.ENVIRONMENTAL_ORBISM, WARP);
        mask(Effects.ENVIRONMENTAL_PATTERNING, WARP | DEPTH);
        mask(Effects.FIELD_OF_VIEW_ALTERATION, WARP | COMPOSITE);
        mask(Effects.FRAME_RATE_SUPPRESSION, TEMPORAL);
        mask(Effects.GEOMETRY, WARP | COMPOSITE | DEPTH);
        mask(Effects.INTERNAL_HALLUCINATION, COMPOSITE);
        mask(Effects.MACHINESCAPES, WARP | COMPOSITE | DEPTH);
        mask(Effects.MAGNIFICATION, COMPOSITE);
        mask(Effects.OBJECT_ACTIVATION, WARP | DEPTH);
        mask(Effects.OBJECT_ALTERATION, WARP | DEPTH);
        mask(Effects.PERSPECTIVE_DISTORTIONS, WARP | COMPOSITE | DEPTH);
        mask(Effects.RECURSION, COMPOSITE);
        mask(Effects.SCENERY_SLICING, TEMPORAL);
        mask(Effects.SYMMETRICAL_TEXTURE_REPETITION, WARP | DEPTH);
        mask(Effects.TEXTURE_LIQUIDATION, LOWRES | COMPOSITE | DEPTH);
        mask(Effects.TRACERS, TEMPORAL);
        mask(Effects.VIBRATING_VISION, WARP);
        mask(Effects.VISUAL_ACUITY_ENHANCEMENT, LOWRES | COMPOSITE);
        mask(Effects.VISUAL_ACUITY_SUPPRESSION, LOWRES | COMPOSITE | DEPTH);
        mask(Effects.VISUAL_DISCONNECTION, WARP | COMPOSITE);
        mask(Effects.VISUAL_DRIFTING, WARP | DEPTH);
        mask(Effects.VISUAL_HAZE, LOWRES | COMPOSITE | DEPTH);
        mask(Effects.VISUAL_TWISTING, WARP);
        mask(Effects.SEDATION, COMPOSITE);
        mask(Effects.INCREASED_BODILY_TEMPERATURE, WARP);
        mask(Effects.TEMPERATURE_REGULATION_SUPPRESSION, WARP);
        mask(Effects.INCREASED_HEART_RATE, COMPOSITE);
        mask(Effects.PUPIL_DILATION, LOWRES | COMPOSITE);
        mask(Effects.SEIZURE, COMPOSITE);
        mask(Effects.SYNAESTHESIA, COMPOSITE);
        // Every other key (entity, camera, sound, HUD, server and input rows) runs no screen pass: 0.
    }

    private ShaderModules() {
    }

    private static ShaderModule[] concat(ShaderModule[]... parts) {
        List<ShaderModule> all = new ArrayList<>();
        for (ShaderModule[] part : parts) {
            all.addAll(List.of(part));
        }
        return all.toArray(new ShaderModule[0]);
    }

    private static void mask(EffectKey key, int mask) {
        MASKS[key.index()] = mask;
    }

    /** The {@link PassPlan} bits of {@code key} from the library table. */
    public static int passMaskOf(EffectKey key) {
        return MASKS[key.index()];
    }

    /** The {@link PassPlan} bits of the key with this index. */
    static int passMaskOf(int index) {
        return MASKS[index];
    }

    /** Every registered module. The shared array is returned without a copy, so callers must not change it. */
    public static ShaderModule[] all() {
        return ALL;
    }

    /** The modules of {@code key}. It allocates, so only tests call it. */
    public static List<ShaderModule> modulesOf(EffectKey key) {
        List<ShaderModule> modules = new ArrayList<>();
        for (ShaderModule module : ALL) {
            if (module.key() == key) {
                modules.add(module);
            }
        }
        return modules;
    }
}
