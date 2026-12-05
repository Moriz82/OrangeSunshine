package moriz.orangesunshine.effect.legacy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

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
        read(p.getAllDrugs());
    }

    /**
     * Reads only the drugs of {@code types}, as if no other drug were active. Plan 3 reads the FS 4.8
     * game-only states this way, because its substances drive the other drugs through
     * {@code LegacyDrugBridge}. Allocates like {@link #readFrom(DrugProperties)}.
     */
    public void readFrom(DrugProperties p, Set<DrugType> types) {
        List<Drug> drugs = new ArrayList<>(types.size());
        for (Drug drug : p.getAllDrugs()) {
            if (types.contains(drug.getType())) {
                drugs.add(drug);
            }
        }
        read(drugs);
    }

    private void read(Collection<Drug> drugs) {
        speed = Drug.SPEED.get(drugs);
        digSpeed = Drug.DIG_SPEED.get(drugs);
        soundVolume = Drug.SOUND_VOLUME.get(drugs);
        breathVolume = Drug.BREATH_VOLUME.get(drugs);
        heartBeatVolume = Drug.HEART_BEAT_VOLUME.get(drugs);
        jumpChance = Drug.JUMP_CHANCE.get(drugs);
        punchChance = Drug.PUNCH_CHANCE.get(drugs);
        handTremble = Drug.HAND_TREMBLE_STRENGTH.get(drugs);
        headMotionInertness = Drug.HEAD_MOTION_INERTNESS.get(drugs);
        weightlessness = Drug.WEIGHTLESSNESS.get(drugs);
        hungerSuppression = Drug.HUNGER_SUPPRESSION.get(drugs);
        drowsyness = Drug.DROWSYNESS.get(drugs);
        viewTremble = Drug.VIEW_TREMBLE_STRENGTH.get(drugs);
        viewWobblyness = Drug.VIEW_WOBBLYNESS.get(drugs);
        doubleVision = Drug.DOUBLE_VISION.get(drugs);
        colorHallucination = Drug.COLOR_HALLUCINATION_STRENGTH.get(drugs);
        movementHallucination = Drug.MOVEMENT_HALLUCINATION_STRENGTH.get(drugs);
        contextualHallucination = Drug.CONTEXTUAL_HALLUCINATION_STRENGTH.get(drugs);
        superSaturation = Drug.SUPER_SATURATION_HALLUCINATION_STRENGTH.get(drugs);
        desaturation = Drug.DESATURATION_HALLUCINATION_STRENGTH.get(drugs);
        inversion = Drug.INVERSION_HALLUCINATION_STRENGTH.get(drugs);
        bloomHallucination = Drug.BLOOM_HALLUCINATION_STRENGTH.get(drugs);
        motionBlur = Drug.MOTION_BLUR.get(drugs);
        alcohol = value(drugs, DrugType.ALCOHOL);
        warmth = value(drugs, DrugType.WARMTH);
        tintArgb = strongestTint(drugs, toArgb(Drug.AggregateModifier.combineColors(Drug::applyContrastColorization, drugs)));
        bloomArgb = toArgb(Drug.AggregateModifier.combineColors(Drug::applyColorBloom, drugs));
    }

    /** The active value of the drug of {@code type} among {@code drugs}, 0 when it is not there. */
    private static float value(Collection<Drug> drugs, DrugType type) {
        for (Drug drug : drugs) {
            if (drug.getType() == type) {
                return (float) drug.getActiveValue();
            }
        }
        return 0f;
    }

    /** The overlay colour with the highest alpha wins over the contrast colour. */
    private static int strongestTint(Collection<Drug> drugs, int argb) {
        int best = argb;
        int bestAlpha = argb >>> 24;
        for (LegacyEffectMapping.Tint tint : LegacyEffectMapping.TINTS) {
            int candidate = tint.argb(value(drugs, tint.type()));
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
