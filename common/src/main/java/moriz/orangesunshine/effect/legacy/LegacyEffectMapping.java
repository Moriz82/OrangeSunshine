package moriz.orangesunshine.effect.legacy;

import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.entity.drug.DrugType;

/** Pure and allocation-free. Implements {@code docs/effect-library.md} section 8. */
public final class LegacyEffectMapping {
    /**
     * Overlay colours copied from {@code DrugVisualOverlay}, {@code PowerOverlayScreenEffect} and
     * {@code WarmthOverlayScreenEffect}. The alpha is {@code min(alphaCap, drugValue * alphaScale)}. The old
     * overlays pulsed over time, so the psychedelic and cannabis colours are the mid values of the pulse.
     */
    public static final Tint[] TINTS = {
        new Tint(DrugType.LSD, 0.30f, 0.12f, 0.35f, 0.18f, 0.18f),
        new Tint(DrugType.PEYOTE, 0.30f, 0.12f, 0.35f, 0.18f, 0.18f),
        new Tint(DrugType.BROWN_SHROOMS, 0.30f, 0.12f, 0.35f, 0.126f, 0.126f),
        new Tint(DrugType.RED_SHROOMS, 0.30f, 0.12f, 0.35f, 0.126f, 0.126f),
        new Tint(DrugType.CANNABIS, 0.40f, 0.55f, 0.20f, 0.12f, 0.12f),
        new Tint(DrugType.MORPHINE, 0f, 0f, 0f, 0.35f, 0.60f),
        new Tint(DrugType.CODEINE, 0f, 0f, 0f, 0.35f, 0.60f),
        new Tint(DrugType.OPIUM, 0f, 0f, 0f, 0.35f, 0.60f),
        new Tint(DrugType.POWER, 0.40f, 0.05f, 0.90f, 0.35f, 0.75f),
        new Tint(DrugType.WARMTH, 1f, 0.50f, 0f, 0.50f, 1f),
    };

    private LegacyEffectMapping() {
    }

    /** One overlay colour of one drug. */
    public record Tint(DrugType type, float r, float g, float b, float alphaScale, float alphaCap) {
        /** The ARGB colour at the given drug value. Alpha 0 when the value is not above 0. */
        public int argb(float drugValue) {
            float a = Math.min(alphaCap, drugValue * alphaScale);
            if (!(a > 0f)) {
                return 0;
            }
            return LegacyInputs.channel(a) << 24 | LegacyInputs.channel(r) << 16 | LegacyInputs.channel(g) << 8
                    | LegacyInputs.channel(b);
        }
    }

    public static void map(LegacyInputs in, EffectSink out) {
        out.add(Effects.STIMULATION, (in.speed - 1f) / 0.25f);
        out.add(Effects.SEDATION, (1f - in.speed) / 0.3f);
        out.add(Effects.STIMULATION, (in.digSpeed - 1f) / 0.25f);
        out.add(Effects.SEDATION, (1f - in.digSpeed) / 0.3f);
        out.add(Effects.AUDITORY_ENHANCEMENT, (in.soundVolume - 1f) / 0.5f);
        out.add(Effects.AUDITORY_SUPPRESSION, (1f - in.soundVolume) / 0.6f);
        out.add(Effects.RESPIRATORY_DEPRESSION, in.breathVolume);
        out.add(Effects.INCREASED_HEART_RATE, in.heartBeatVolume);
        out.add(Effects.MOTOR_CONTROL_LOSS, in.jumpChance * 100f);
        out.add(Effects.MOTOR_CONTROL_LOSS, in.punchChance * 100f);
        out.add(Effects.MOTOR_CONTROL_LOSS, in.handTremble);
        out.add(Effects.MOTOR_CONTROL_LOSS, in.headMotionInertness);
        out.add(Effects.PERCEPTION_OF_BODILY_LIGHTNESS, in.weightlessness);
        out.add(Effects.APPETITE_SUPPRESSION, in.hungerSuppression);
        out.add(Effects.SEDATION, in.drowsyness);
        out.add(Effects.VIBRATING_VISION, in.viewTremble);
        out.add(Effects.DIZZINESS, in.viewWobblyness);
        out.add(Effects.DOUBLE_VISION, in.doubleVision);
        out.add(Effects.COLOUR_SHIFTING, in.colorHallucination);
        out.add(Effects.VISUAL_DRIFTING, in.movementHallucination);
        out.add(Effects.EXTERNAL_HALLUCINATION, in.contextualHallucination);
        out.add(Effects.TRANSFORMATIONS, in.contextualHallucination);
        out.add(Effects.COLOUR_ENHANCEMENT, in.superSaturation);
        out.add(Effects.COLOUR_SUPPRESSION, in.desaturation);
        out.add(Effects.COLOUR_REPLACEMENT, in.inversion);
        out.add(Effects.VISUAL_HAZE, in.bloomHallucination);
        out.add(Effects.DIFFRACTION, 0.5f * in.bloomHallucination);
        out.add(Effects.TRACERS, in.motionBlur);
        float tintAlpha = (in.tintArgb >>> 24) / 255f;
        if (tintAlpha > 0f) {
            out.add(Effects.COLOUR_TINTING, tintAlpha);
            out.setTintRgb(in.tintArgb & 0xFFFFFF);
        }
        out.add(Effects.DIFFRACTION, (in.bloomArgb >>> 24) / 255f);
        out.add(Effects.NAUSEA, 0.8f * in.alcohol);
        out.add(Effects.DIZZINESS, 0.6f * in.alcohol);
        out.add(Effects.INCREASED_BODILY_TEMPERATURE, 1.15f * in.warmth);
    }
}
