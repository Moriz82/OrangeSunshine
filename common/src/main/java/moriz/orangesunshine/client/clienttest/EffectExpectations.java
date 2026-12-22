package moriz.orangesunshine.client.clienttest;

import java.util.Set;

import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;

/**
 * What the effect screenshot harness may expect of each key (Plan 4 Task 6). {@link #kind} follows the library
 * pass column ({@code EffectExpectationsTest} checks the rule). A key is {@link #implemented} once its module task
 * (Tasks 8 to 17, 15b) has landed: each of those tasks adds its keys to {@link #IMPLEMENTED} in its own commit.
 */
public final class EffectExpectations {
    /** How a key shows in a screenshot. */
    public enum Kind {
        /** A full-screen pass (F1, F2, L) that a still shot shows. */
        SCREEN,
        /** The temporal pass (F3): it shows only under motion. */
        SCREEN_TEMPORAL,
        /** A camera, FOV or hand transform. */
        CAMERA,
        /** Entity render state. */
        ENTITY,
        /** Sound, HUD or server modules: nothing on the screen. */
        NON_SCREEN,
        /** {@code visual/breakthrough}: forced through {@code EffectOverrides.breakthrough}. */
        BREAKTHROUGH
    }

    /** Keys whose module has landed on R2. */
    private static final Set<EffectKey> IMPLEMENTED = Set.of(
            // Task 8: the warp uber-pass modules (F1).
            Effects.VISUAL_DRIFTING, Effects.DOUBLE_VISION, Effects.VIBRATING_VISION,
            Effects.SYMMETRICAL_TEXTURE_REPETITION, Effects.ENVIRONMENTAL_CUBISM, Effects.ENVIRONMENTAL_ORBISM,
            Effects.DEPTH_PERCEPTION_DISTORTIONS, Effects.PERSPECTIVE_DISTORTIONS, Effects.VISUAL_TWISTING,
            Effects.OBJECT_ALTERATION, Effects.OBJECT_ACTIVATION, Effects.FIELD_OF_VIEW_ALTERATION,
            Effects.INCREASED_BODILY_TEMPERATURE);

    private EffectExpectations() {
    }

    public static boolean implemented(EffectKey key) {
        return IMPLEMENTED.contains(key);
    }

    public static Kind kind(EffectKey key) {
        if (key.equals(Effects.BREAKTHROUGH)) {
            return Kind.BREAKTHROUGH;
        }
        // An implemented key with an F1 part is shot for its shader part (Task 8). Tasks 12 and 13 add the entity and
        // camera parts of these keys without changing the kind.
        if (IMPLEMENTED.contains(key)) {
            switch (key.id().getPath()) {
                case "visual/perspective_distortions", "visual/object_activation", "visual/object_alteration" -> {
                    return Kind.SCREEN;
                }
                default -> {
                }
            }
        }
        // Library section 4 to 7 pass columns.
        return switch (key.id().getPath()) {
            case "visual/frame_rate_suppression", "visual/scenery_slicing", "visual/tracers" -> Kind.SCREEN_TEMPORAL;
            case "visual/magnification", "visual/perspective_distortions", "visual/perspective_hallucinations",
                    "physical/motor_control_loss", "physical/nausea", "physical/pain_relief",
                    "physical/increased_perspiration", "physical/dizziness", "physical/changes_in_felt_gravity",
                    "physical/seizure" -> Kind.CAMERA;
            case "visual/autonomous_entities", "visual/external_hallucination", "visual/object_activation",
                    "visual/object_alteration", "visual/peripheral_information_misinterpretation",
                    "visual/shadow_people", "visual/transformations" -> Kind.ENTITY;
            case "physical/sedation", "physical/increased_bodily_temperature", "physical/temperature_regulation_suppression",
                    "physical/increased_heart_rate", "physical/pupil_dilation", "cognitive/synaesthesia" -> Kind.SCREEN;
            default -> key.id().getPath().startsWith("visual/") ? Kind.SCREEN : Kind.NON_SCREEN;
        };
    }

    /**
     * The scene a {@link Kind#SCREEN} key is shot in (ruling P4-R13): {@code SURFACES} for keys that act on near
     * geometry or depth and for drifting (its reference row), {@code NIGHT_LIGHTS} for double vision (its reference
     * row), {@code DAY} otherwise.
     */
    public static EffectScene.Variant scene(EffectKey key) {
        return switch (key.id().getPath()) {
            case "visual/depth_perception_distortions", "visual/object_activation", "visual/object_alteration",
                    "visual/field_of_view_alteration", "visual/symmetrical_texture_repetition",
                    "visual/perspective_distortions", "visual/visual_drifting" -> EffectScene.Variant.SURFACES;
            case "visual/double_vision" -> EffectScene.Variant.NIGHT_LIGHTS;
            default -> EffectScene.Variant.DAY;
        };
    }

    /**
     * The period in seconds of shader time of a key's visible term when that term oscillates, 0 otherwise (ruling
     * P4-R13). Its visibility is the largest of 4 shots a quarter period apart. Depth parallax and twisting use
     * {@code sin(2 pi t / 16)}, block breathing {@code sin(2 pi t / 4)}, the object-alteration bend the drifting clock
     * at 1 / 4 Hz (library section 4.1). Vibration shakes at 12 and 7.5 Hz: shots a quarter of 1 / 12 s apart reach
     * a phase where both terms are above half their amplitude (review M13).
     */
    public static float oscillationPeriod(EffectKey key) {
        return switch (key.id().getPath()) {
            case "visual/depth_perception_distortions", "visual/visual_twisting" -> 16f;
            case "visual/object_activation", "visual/object_alteration" -> 4f;
            case "visual/vibrating_vision" -> 1f / 12f;
            default -> 0f;
        };
    }

    /**
     * The fixed shader time in seconds of a key's shots: {@link EffectScreenshotScenarios#SHOT_TIME}, and for depth
     * perception the first peak of {@code sin(2 pi t / 16)} at 4 s (ruling P4-R21), so its stills show the effect.
     */
    public static float shotTime(EffectKey key) {
        return key.id().getPath().equals("visual/depth_perception_distortions") ? 4f : EffectScreenshotScenarios.SHOT_TIME;
    }

    /** The number of wiki levels {@code N} of the library mapping {@code L = ceil(N i)}, 0 for a key without levels. */
    public static int levels(EffectKey key) {
        return switch (key.id().getPath()) {
            case "visual/double_vision", "auditory/auditory_hallucinations" -> 3;
            case "visual/external_hallucination", "visual/tracers", "visual/visual_disconnection", "visual/visual_drifting" -> 4;
            case "visual/autonomous_entities", "visual/internal_hallucination" -> 5;
            case "visual/geometry" -> 8;
            default -> 0;
        };
    }

    /**
     * The intensities a {@link Kind#SCREEN} key is shot at: 0, 0.25, 0.5, 1 and, for a key with levels, each level
     * midpoint {@code (L - 0.5) / N}. Sorted, no repeats.
     */
    public static float[] screenIntensities(EffectKey key) {
        int n = levels(key);
        java.util.TreeSet<Float> values = new java.util.TreeSet<>(java.util.List.of(0f, 0.25f, 0.5f, 1f));
        for (int l = 1; l <= n; l++) {
            values.add((l - 0.5f) / n);
        }
        float[] out = new float[values.size()];
        int i = 0;
        for (float v : values) {
            out[i++] = v;
        }
        return out;
    }
}
