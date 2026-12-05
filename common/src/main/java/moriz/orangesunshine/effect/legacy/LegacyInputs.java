package moriz.orangesunshine.effect.legacy;

import moriz.orangesunshine.entity.drug.Drug;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;

/**
 * The legacy {@link Drug} modifiers that {@code docs/effect-library.md} section 8 maps to effects. {@link #readFrom}
 * allocates (the modifiers and colour functions do), so it runs once per tick and never per frame. The defaults are
 * the sober values.
 */
public final class LegacyInputs {
    public float speed = 1f;
    public float digSpeed = 1f;
    public float soundVolume = 1f;
    public float breathVolume;
    public float heartBeatVolume;
    public float jumpChance;
    public float punchChance;
    public float handTremble;
    public float headMotionInertness;
    public float weightlessness;
    public float hungerSuppression;
    public float drowsyness;
    public float viewTremble;
    public float viewWobblyness;
    public float doubleVision;
    public float colorHallucination;
    public float movementHallucination;
    public float contextualHallucination;
    public float superSaturation;
    public float desaturation;
    public float inversion;
    public float bloomHallucination;
    public float motionBlur;
    public float alcohol;
    public float warmth;
    /** Contrast colorization or the strongest per-drug overlay colour, as ARGB. Alpha 0 means no tint. */
    public int tintArgb;
    /** Bloom colour as ARGB. Only the alpha is used. */
    public int bloomArgb;

    public void readFrom(DrugProperties p) {
        speed = p.getModifier(Drug.SPEED);
        digSpeed = p.getModifier(Drug.DIG_SPEED);
        soundVolume = p.getModifier(Drug.SOUND_VOLUME);
        breathVolume = p.getModifier(Drug.BREATH_VOLUME);
        heartBeatVolume = p.getModifier(Drug.HEART_BEAT_VOLUME);
        jumpChance = p.getModifier(Drug.JUMP_CHANCE);
        punchChance = p.getModifier(Drug.PUNCH_CHANCE);
        handTremble = p.getModifier(Drug.HAND_TREMBLE_STRENGTH);
        headMotionInertness = p.getModifier(Drug.HEAD_MOTION_INERTNESS);
        weightlessness = p.getModifier(Drug.WEIGHTLESSNESS);
        hungerSuppression = p.getModifier(Drug.HUNGER_SUPPRESSION);
        drowsyness = p.getModifier(Drug.DROWSYNESS);
        viewTremble = p.getModifier(Drug.VIEW_TREMBLE_STRENGTH);
        viewWobblyness = p.getModifier(Drug.VIEW_WOBBLYNESS);
        doubleVision = p.getModifier(Drug.DOUBLE_VISION);
        colorHallucination = p.getModifier(Drug.COLOR_HALLUCINATION_STRENGTH);
        movementHallucination = p.getModifier(Drug.MOVEMENT_HALLUCINATION_STRENGTH);
        contextualHallucination = p.getModifier(Drug.CONTEXTUAL_HALLUCINATION_STRENGTH);
        superSaturation = p.getModifier(Drug.SUPER_SATURATION_HALLUCINATION_STRENGTH);
        desaturation = p.getModifier(Drug.DESATURATION_HALLUCINATION_STRENGTH);
        inversion = p.getModifier(Drug.INVERSION_HALLUCINATION_STRENGTH);
        bloomHallucination = p.getModifier(Drug.BLOOM_HALLUCINATION_STRENGTH);
        motionBlur = p.getModifier(Drug.MOTION_BLUR);
        alcohol = p.getDrugValue(DrugType.ALCOHOL);
        warmth = p.getDrugValue(DrugType.WARMTH);
        tintArgb = strongestTint(p, toArgb(Drug.CONTRAST_COLORIZATION.apply(p)));
        bloomArgb = toArgb(Drug.BLOOM.apply(p));
    }

    /** The overlay colour with the highest alpha wins over the contrast colour. */
    private static int strongestTint(DrugProperties p, int argb) {
        int best = argb;
        int bestAlpha = argb >>> 24;
        for (LegacyEffectMapping.Tint tint : LegacyEffectMapping.TINTS) {
            int candidate = tint.argb(p.getDrugValue(tint.type()));
            if ((candidate >>> 24) > bestAlpha) {
                best = candidate;
                bestAlpha = candidate >>> 24;
            }
        }
        return best;
    }

    private static int toArgb(float[] rgba) {
        return channel(rgba[3]) << 24 | channel(rgba[0]) << 16 | channel(rgba[1]) << 8 | channel(rgba[2]);
    }

    static int channel(float v) {
        return Math.round((v > 0f ? (v > 1f ? 1f : v) : 0f) * 255f);
    }
}
