package moriz.orangesunshine.effect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * Registry of effect keys. {@code docs/effect-library.md} is the authority for the ids, aliases and omitted ids,
 * and {@code EffectsMatchLibraryDocTest} keeps this class equal to it. Keys are declared in library order, so an
 * index never changes while the library rows stay in place.
 */
public final class Effects {
    private static final List<EffectKey> ALL = new ArrayList<>();

    public static final EffectKey AFTER_IMAGES = key("visual/after_images", EffectCategory.VISUAL);
    public static final EffectKey AUTONOMOUS_ENTITIES = key("visual/autonomous_entities", EffectCategory.VISUAL);
    public static final EffectKey BREAKTHROUGH = key("visual/breakthrough", EffectCategory.VISUAL);
    public static final EffectKey BRIGHTNESS_ALTERATION = key("visual/brightness_alteration", EffectCategory.VISUAL);
    public static final EffectKey CHROMATIC_ABERRATION = key("visual/chromatic_aberration", EffectCategory.VISUAL);
    public static final EffectKey COLOUR_ENHANCEMENT = key("visual/colour_enhancement", EffectCategory.VISUAL);
    public static final EffectKey COLOUR_REPLACEMENT = key("visual/colour_replacement", EffectCategory.VISUAL);
    public static final EffectKey COLOUR_SHIFTING = key("visual/colour_shifting", EffectCategory.VISUAL);
    public static final EffectKey COLOUR_SUPPRESSION = key("visual/colour_suppression", EffectCategory.VISUAL);
    public static final EffectKey COLOUR_TINTING = key("visual/colour_tinting", EffectCategory.VISUAL);
    public static final EffectKey DEPTH_PERCEPTION_DISTORTIONS = key("visual/depth_perception_distortions", EffectCategory.VISUAL);
    public static final EffectKey DIFFRACTION = key("visual/diffraction", EffectCategory.VISUAL);
    public static final EffectKey DOUBLE_VISION = key("visual/double_vision", EffectCategory.VISUAL);
    public static final EffectKey ENVIRONMENTAL_CUBISM = key("visual/environmental_cubism", EffectCategory.VISUAL);
    public static final EffectKey ENVIRONMENTAL_ORBISM = key("visual/environmental_orbism", EffectCategory.VISUAL);
    public static final EffectKey ENVIRONMENTAL_PATTERNING = key("visual/environmental_patterning", EffectCategory.VISUAL);
    public static final EffectKey EXTERNAL_HALLUCINATION = key("visual/external_hallucination", EffectCategory.VISUAL);
    public static final EffectKey FIELD_OF_VIEW_ALTERATION = key("visual/field_of_view_alteration", EffectCategory.VISUAL);
    public static final EffectKey FRAME_RATE_SUPPRESSION = key("visual/frame_rate_suppression", EffectCategory.VISUAL);
    public static final EffectKey GEOMETRY = key("visual/geometry", EffectCategory.VISUAL);
    public static final EffectKey INTERNAL_HALLUCINATION = key("visual/internal_hallucination", EffectCategory.VISUAL);
    public static final EffectKey MACHINESCAPES = key("visual/machinescapes", EffectCategory.VISUAL);
    public static final EffectKey MAGNIFICATION = key("visual/magnification", EffectCategory.VISUAL);
    public static final EffectKey OBJECT_ACTIVATION = key("visual/object_activation", EffectCategory.VISUAL);
    public static final EffectKey OBJECT_ALTERATION = key("visual/object_alteration", EffectCategory.VISUAL);
    public static final EffectKey PERIPHERAL_INFORMATION_MISINTERPRETATION = key("visual/peripheral_information_misinterpretation", EffectCategory.VISUAL);
    public static final EffectKey PERSPECTIVE_DISTORTIONS = key("visual/perspective_distortions", EffectCategory.VISUAL);
    public static final EffectKey PERSPECTIVE_HALLUCINATIONS = key("visual/perspective_hallucinations", EffectCategory.VISUAL);
    public static final EffectKey RECURSION = key("visual/recursion", EffectCategory.VISUAL);
    public static final EffectKey SCENERY_SLICING = key("visual/scenery_slicing", EffectCategory.VISUAL);
    public static final EffectKey SHADOW_PEOPLE = key("visual/shadow_people", EffectCategory.VISUAL);
    public static final EffectKey SYMMETRICAL_TEXTURE_REPETITION = key("visual/symmetrical_texture_repetition", EffectCategory.VISUAL);
    public static final EffectKey TEXTURE_LIQUIDATION = key("visual/texture_liquidation", EffectCategory.VISUAL);
    public static final EffectKey TRACERS = key("visual/tracers", EffectCategory.VISUAL);
    public static final EffectKey TRANSFORMATIONS = key("visual/transformations", EffectCategory.VISUAL);
    public static final EffectKey VIBRATING_VISION = key("visual/vibrating_vision", EffectCategory.VISUAL);
    public static final EffectKey VISUAL_ACUITY_ENHANCEMENT = key("visual/visual_acuity_enhancement", EffectCategory.VISUAL);
    public static final EffectKey VISUAL_ACUITY_SUPPRESSION = key("visual/visual_acuity_suppression", EffectCategory.VISUAL);
    public static final EffectKey VISUAL_DISCONNECTION = key("visual/visual_disconnection", EffectCategory.VISUAL);
    public static final EffectKey VISUAL_DRIFTING = key("visual/visual_drifting", EffectCategory.VISUAL);
    public static final EffectKey VISUAL_HAZE = key("visual/visual_haze", EffectCategory.VISUAL);
    public static final EffectKey VISUAL_TWISTING = key("visual/visual_twisting", EffectCategory.VISUAL);
    public static final EffectKey AUDITORY_ENHANCEMENT = key("auditory/auditory_enhancement", EffectCategory.AUDITORY);
    public static final EffectKey AUDITORY_DISTORTION = key("auditory/auditory_distortion", EffectCategory.AUDITORY);
    public static final EffectKey AUDITORY_HALLUCINATIONS = key("auditory/auditory_hallucinations", EffectCategory.AUDITORY);
    public static final EffectKey AUDITORY_SUPPRESSION = key("auditory/auditory_suppression", EffectCategory.AUDITORY);
    public static final EffectKey RINGING_IN_EARS = key("auditory/ringing_in_ears", EffectCategory.AUDITORY);
    public static final EffectKey STIMULATION = key("physical/stimulation", EffectCategory.PHYSICAL);
    public static final EffectKey STRENGTH_ENHANCEMENT = key("physical/strength_enhancement", EffectCategory.PHYSICAL);
    public static final EffectKey SEDATION = key("physical/sedation", EffectCategory.PHYSICAL);
    public static final EffectKey MOTOR_CONTROL_LOSS = key("physical/motor_control_loss", EffectCategory.PHYSICAL);
    public static final EffectKey NAUSEA = key("physical/nausea", EffectCategory.PHYSICAL);
    public static final EffectKey APPETITE_SUPPRESSION = key("physical/appetite_suppression", EffectCategory.PHYSICAL);
    public static final EffectKey APPETITE_ENHANCEMENT = key("physical/appetite_enhancement", EffectCategory.PHYSICAL);
    public static final EffectKey INCREASED_BODILY_TEMPERATURE = key("physical/increased_bodily_temperature", EffectCategory.PHYSICAL);
    public static final EffectKey TEMPERATURE_REGULATION_SUPPRESSION = key("physical/temperature_regulation_suppression", EffectCategory.PHYSICAL);
    public static final EffectKey PAIN_RELIEF = key("physical/pain_relief", EffectCategory.PHYSICAL);
    public static final EffectKey PHYSICAL_EUPHORIA = key("physical/physical_euphoria", EffectCategory.PHYSICAL);
    public static final EffectKey INCREASED_HEART_RATE = key("physical/increased_heart_rate", EffectCategory.PHYSICAL);
    public static final EffectKey INCREASED_PERSPIRATION = key("physical/increased_perspiration", EffectCategory.PHYSICAL);
    public static final EffectKey PUPIL_DILATION = key("physical/pupil_dilation", EffectCategory.PHYSICAL);
    public static final EffectKey DIZZINESS = key("physical/dizziness", EffectCategory.PHYSICAL);
    public static final EffectKey RESPIRATORY_DEPRESSION = key("physical/respiratory_depression", EffectCategory.PHYSICAL);
    public static final EffectKey PERCEPTION_OF_BODILY_LIGHTNESS = key("physical/perception_of_bodily_lightness", EffectCategory.PHYSICAL);
    public static final EffectKey PERCEPTION_OF_BODILY_HEAVINESS = key("physical/perception_of_bodily_heaviness", EffectCategory.PHYSICAL);
    public static final EffectKey CHANGES_IN_FELT_GRAVITY = key("physical/changes_in_felt_gravity", EffectCategory.PHYSICAL);
    public static final EffectKey SEIZURE = key("physical/seizure", EffectCategory.PHYSICAL);
    public static final EffectKey LANGUAGE_SUPPRESSION = key("cognitive/language_suppression", EffectCategory.COGNITIVE);
    public static final EffectKey TIME_DISTORTION = key("cognitive/time_distortion", EffectCategory.COGNITIVE);
    public static final EffectKey THOUGHT_LOOPS = key("cognitive/thought_loops", EffectCategory.COGNITIVE);
    public static final EffectKey MEMORY_SUPPRESSION = key("cognitive/memory_suppression", EffectCategory.COGNITIVE);
    public static final EffectKey SYNAESTHESIA = key("cognitive/synaesthesia", EffectCategory.COGNITIVE);
    public static final EffectKey INCREASED_MUSIC_APPRECIATION = key("cognitive/increased_music_appreciation", EffectCategory.COGNITIVE);

    public static final int COUNT = ALL.size();

    private static final List<EffectKey> ALL_VIEW = List.copyOf(ALL);
    private static final EffectKey[] BY_INDEX = ALL.toArray(new EffectKey[0]);
    private static final Map<Identifier, EffectKey> BY_ID = new HashMap<>();
    private static final Map<Identifier, EffectKey> ALIAS_TARGETS = new HashMap<>();
    private static final Map<Identifier, Identifier> ALIASES;
    private static final Set<Identifier> OMITTED;

    static {
        for (EffectKey key : ALL) {
            BY_ID.put(key.id(), key);
        }
        String[][] aliasRows = {
            {"visual/entity_contact", "visual/autonomous_entities"},
            {"visual/pattern_recognition_enhancement", "visual/environmental_patterning"},
            {"visual/pattern_recognition_suppression", "cognitive/memory_suppression"},
            {"visual/scenarios_and_plots", "visual/internal_hallucination"},
            {"visual/settings_sceneries_and_landscapes", "visual/internal_hallucination"},
            {"visual/unspeakable_horrors", "visual/shadow_people"},
            {"visual/visual_snow", "visual/geometry"},
            {"auditory/auditory_hallucination", "auditory/auditory_hallucinations"},
            {"auditory/auditory_acuity_suppression", "auditory/auditory_suppression"},
            {"physical/pupil_constriction", "visual/brightness_alteration"},
            {"physical/muscle_spasms", "physical/motor_control_loss"},
            {"physical/muscle_contractions", "physical/motor_control_loss"},
            {"physical/muscle_tremors", "physical/motor_control_loss"},
            {"physical/physical_disconnection", "physical/motor_control_loss"},
            {"physical/physical_fatigue", "physical/sedation"},
            {"physical/stamina_enhancement", "physical/stimulation"},
            {"physical/photophobia", "physical/pupil_dilation"},
            {"physical/optical_sliding", "visual/visual_drifting"},
            {"cognitive/ego_death", "cognitive/memory_suppression"},
            {"cognitive/amnesia", "cognitive/memory_suppression"},
            {"cognitive/cognitive_disconnection", "cognitive/memory_suppression"},
            {"cognitive/deja_vu", "cognitive/thought_loops"},
            {"cognitive/dream_potentiation", "visual/internal_hallucination"},
            {"cognitive/autonomous_voice_communication", "visual/autonomous_entities"},
            {"cognitive/anxiety", "physical/increased_heart_rate"},
            {"cognitive/paranoia", "visual/shadow_people"},
            {"cognitive/feelings_of_impending_doom", "visual/shadow_people"},
            {"cognitive/delusion", "visual/external_hallucination"},
            {"cognitive/psychosis", "visual/external_hallucination"},
            {"cognitive/delirium", "visual/external_hallucination"},
            {"cognitive/confusion", "cognitive/language_suppression"},
            {"cognitive/thought_disorganization", "cognitive/language_suppression"},
            {"cognitive/thought_deceleration", "physical/sedation"},
            {"cognitive/sleepiness", "physical/sedation"},
            {"cognitive/thought_acceleration", "physical/stimulation"},
            {"cognitive/wakefulness", "physical/stimulation"},
        };
        Map<Identifier, Identifier> aliases = new LinkedHashMap<>();
        for (String[] row : aliasRows) {
            Identifier from = id(row[0]);
            Identifier to = id(row[1]);
            aliases.put(from, to);
            ALIAS_TARGETS.put(from, BY_ID.get(to));
        }
        ALIASES = Collections.unmodifiableMap(aliases);
        String[] omittedRows = {
            "visual/frame_rate_enhancement",
            "physical/dehydration",
            "physical/increased_blood_pressure",
            "physical/difficulty_urinating",
            "physical/spontaneous_bodily_sensations",
            "physical/tactile_enhancement",
            "physical/orgasm_suppression",
            "physical/constipation",
            "physical/vasoconstriction",
            "cognitive/perceived_exposure_to_inner_mechanics_of_consciousness",
            "cognitive/compulsive_redosing",
            "cognitive/cognitive_euphoria",
            "physical/abnormal_heartbeat",
            "physical/body_odor_alteration",
            "physical/bowel_movements",
            "physical/brain_zaps",
            "physical/bronchodilation",
            "physical/cough_suppression",
            "physical/darker_urine",
            "physical/decreased_blood_pressure",
            "physical/decreased_bodily_temperature",
            "physical/decreased_heart_rate",
            "physical/delirium_tremens",
            "physical/diarrhea",
            "physical/dry_mouth",
            "physical/excessive_yawning",
            "physical/frequent_urination",
            "physical/headache_suppression",
            "physical/headaches",
            "physical/increased_salivation",
            "physical/insomnia",
            "physical/itchiness",
            "physical/mouth_numbing",
            "physical/muscle_cramps",
            "physical/muscle_relaxation",
            "physical/muscle_tension",
            "physical/nausea_suppression",
            "physical/neurogenesis",
            "physical/neuroplasticity",
            "physical/neurotoxicity",
            "physical/rapid_breathing",
            "physical/red_eye",
            "physical/restless_legs",
            "physical/runny_nose",
            "physical/seizure_suppression",
            "physical/skin_flushing",
            "physical/sleep_paralysis",
            "physical/stomach_bloating",
            "physical/stomach_cramps",
            "physical/sudden_loss_of_consciousness_when_walking",
            "physical/teeth_grinding",
            "physical/vasodilation",
            "physical/watery_eyes",
            "physical/bodily_control_enhancement",
            "physical/physical_autonomy",
            "physical/spatial_disorientation",
            "physical/bodily_pressures",
            "physical/changes_in_felt_bodily_form",
            "physical/gustatory_enhancement",
            "physical/gustatory_hallucination",
            "physical/olfactory_enhancement",
            "physical/olfactory_hallucination",
            "physical/photosensitivity",
            "physical/spontaneous_physical_sensations",
            "physical/spontaneous_tactile_sensations",
            "physical/tactile_hallucination",
            "physical/tactile_suppression",
            "physical/decreased_libido",
            "physical/increased_libido",
            "physical/temporary_erectile_dysfunction",
            "cognitive/addiction_suppression",
            "cognitive/analysis_enhancement",
            "cognitive/analysis_suppression",
            "cognitive/anxiety_suppression",
            "cognitive/catharsis",
            "cognitive/cognitive_dysphoria",
            "cognitive/cognitive_fatigue",
            "cognitive/conceptual_thinking",
            "cognitive/creativity_enhancement",
            "cognitive/creativity_suppression",
            "cognitive/depersonalization",
            "cognitive/depression",
            "cognitive/depression_reduction",
            "cognitive/derealization",
            "cognitive/disinhibition",
            "cognitive/dream_suppression",
            "cognitive/ego_inflation",
            "cognitive/ego_replacement",
            "cognitive/emotion_enhancement",
            "cognitive/emotion_suppression",
            "cognitive/empathy_affection_and_sociability_enhancement",
            "cognitive/enhancement_and_suppression_cycles",
            "cognitive/euthymia",
            "cognitive/existential_self_realization",
            "cognitive/feelings_of_eternalism",
            "cognitive/feelings_of_interdependent_opposites",
            "cognitive/feelings_of_self_design",
            "cognitive/focus_enhancement",
            "cognitive/focus_suppression",
            "cognitive/identity_alteration",
            "cognitive/immersion_enhancement",
            "cognitive/increased_sense_of_humor",
            "cognitive/information_processing_suppression",
            "cognitive/introspection",
            "cognitive/irritability",
            "cognitive/laughter_fits",
            "cognitive/mania",
            "cognitive/memory_enhancement",
            "cognitive/memory_formation_enhancement",
            "cognitive/mindfulness",
            "cognitive/motivation_enhancement",
            "cognitive/motivation_suppression",
            "cognitive/multiple_thought_streams",
            "cognitive/near_death_experience",
            "cognitive/novelty_enhancement",
            "cognitive/personal_bias_suppression",
            "cognitive/personal_meaning_enhancement",
            "cognitive/personality_regression",
            "cognitive/feelings_of_predeterminism",
            "cognitive/rebound_anxiety",
            "cognitive/rejuvenation",
            "cognitive/residual_sleepiness",
            "cognitive/simultaneous_emotions",
            "cognitive/spirituality_enhancement",
            "cognitive/suggestibility_enhancement",
            "cognitive/suggestibility_suppression",
            "cognitive/thought_connectivity",
            "cognitive/thought_organization",
            "cognitive/unity_and_interconnectedness",
            "cognitive/visual_temporal_spatial_cognitive_distortion",
            "cognitive/decreased_libido",
            "cognitive/increased_libido",
            "cognitive/suicidal_ideation",
        };
        Set<Identifier> omitted = new HashSet<>();
        for (String row : omittedRows) {
            omitted.add(id(row));
        }
        OMITTED = Collections.unmodifiableSet(omitted);
    }

    private Effects() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("orangesunshine", path);
    }

    private static EffectKey key(String path, EffectCategory category) {
        EffectKey key = new EffectKey(id(path), ALL.size(), category);
        ALL.add(key);
        return key;
    }

    public static EffectKey byIndex(int index) {
        return BY_INDEX[index];
    }

    public static List<EffectKey> all() {
        return ALL_VIEW;
    }

    /** Resolves a key id or an alias to its key. Omitted ids without an alias resolve to empty. */
    public static Optional<EffectKey> resolve(Identifier id) {
        EffectKey key = BY_ID.get(id);
        if (key == null) {
            key = ALIAS_TARGETS.get(id);
        }
        return Optional.ofNullable(key);
    }

    /** True for keys, aliases and omitted ids. */
    public static boolean isKnown(Identifier id) {
        return BY_ID.containsKey(id) || ALIASES.containsKey(id) || OMITTED.contains(id);
    }

    public static Map<Identifier, EffectKey> aliases() {
        return Collections.unmodifiableMap(ALIAS_TARGETS);
    }

    public static Set<Identifier> omitted() {
        return OMITTED;
    }
}
