package moriz.orangesunshine.effect.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.test.AllocationProbe;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** One test per row of docs/effect-library.md section 8. */
class LegacyEffectMappingTest {
    private final LegacyInputs in = new LegacyInputs();
    private final MutableEffectIntensities out = new MutableEffectIntensities();

    private void map() {
        out.clear();
        LegacyEffectMapping.map(in, out);
    }

    private void expect(EffectKey key, float value) {
        assertEquals(value, out.get(key), 1e-5f, key.id().toString());
    }

    @Test void defaultInputsAreSober() {
        map();
        assertTrue(out.isEmpty());
    }

    @Test void speedAboveOneIsStimulation() {
        in.speed = 1.25f;
        map();
        expect(Effects.STIMULATION, 1f);
        expect(Effects.SEDATION, 0f);
    }

    @Test void speedBelowOneIsSedation() {
        in.speed = 0.85f;
        map();
        expect(Effects.SEDATION, 0.5f);
        expect(Effects.STIMULATION, 0f);
    }

    @Test void digSpeedMapsLikeSpeed() {
        in.digSpeed = 1.125f;
        map();
        expect(Effects.STIMULATION, 0.5f);
        in.digSpeed = 0.88f;
        map();
        expect(Effects.SEDATION, 0.4f);
    }

    @Test void soundVolumeAboveOneIsEnhancement() {
        in.soundVolume = 1.25f;
        map();
        expect(Effects.AUDITORY_ENHANCEMENT, 0.5f);
        expect(Effects.AUDITORY_SUPPRESSION, 0f);
    }

    @Test void soundVolumeBelowOneIsSuppression() {
        in.soundVolume = 0.7f;
        map();
        expect(Effects.AUDITORY_SUPPRESSION, 0.5f);
        expect(Effects.AUDITORY_ENHANCEMENT, 0f);
    }

    @Test void breathVolumeIsRespiratoryDepression() {
        in.breathVolume = 0.3f;
        map();
        expect(Effects.RESPIRATORY_DEPRESSION, 0.3f);
    }

    @Test void heartBeatVolumeIsIncreasedHeartRate() {
        in.heartBeatVolume = 0.4f;
        map();
        expect(Effects.INCREASED_HEART_RATE, 0.4f);
    }

    @Test void chancesAreScaledByOneHundred() {
        in.jumpChance = 0.002f;
        map();
        expect(Effects.MOTOR_CONTROL_LOSS, 0.2f);
        in.jumpChance = 0f;
        in.punchChance = 0.003f;
        map();
        expect(Effects.MOTOR_CONTROL_LOSS, 0.3f);
    }

    @Test void trembleAndInertnessAreMotorControlLoss() {
        in.handTremble = 0.5f;
        map();
        expect(Effects.MOTOR_CONTROL_LOSS, 0.5f);
        in.handTremble = 0f;
        in.headMotionInertness = 0.25f;
        map();
        expect(Effects.MOTOR_CONTROL_LOSS, 0.25f);
    }

    @Test void motorControlLossContributionsCombineWithProbabilisticOr() {
        in.handTremble = 0.5f;
        in.headMotionInertness = 0.5f;
        map();
        expect(Effects.MOTOR_CONTROL_LOSS, 0.75f);
    }

    @Test void weightlessnessIsBodilyLightness() {
        in.weightlessness = 0.6f;
        map();
        expect(Effects.PERCEPTION_OF_BODILY_LIGHTNESS, 0.6f);
    }

    @Test void hungerSuppressionIsAppetiteSuppression() {
        in.hungerSuppression = 0.7f;
        map();
        expect(Effects.APPETITE_SUPPRESSION, 0.7f);
    }

    @Test void drowsynessIsSedationAndCombinesWithSpeed() {
        in.drowsyness = 0.5f;
        map();
        expect(Effects.SEDATION, 0.5f);
        in.speed = 0.85f;
        map();
        expect(Effects.SEDATION, 0.75f);
    }

    @Test void viewTrembleIsVibratingVision() {
        in.viewTremble = 0.2f;
        map();
        expect(Effects.VIBRATING_VISION, 0.2f);
    }

    @Test void viewWobblynessIsDizziness() {
        in.viewWobblyness = 0.4f;
        map();
        expect(Effects.DIZZINESS, 0.4f);
    }

    @Test void doubleVisionMapsDirectly() {
        in.doubleVision = 0.35f;
        map();
        expect(Effects.DOUBLE_VISION, 0.35f);
    }

    @Test void colourHallucinationIsColourShifting() {
        in.colorHallucination = 0.3f;
        map();
        expect(Effects.COLOUR_SHIFTING, 0.3f);
    }

    @Test void movementHallucinationIsVisualDrifting() {
        in.movementHallucination = 0.45f;
        map();
        expect(Effects.VISUAL_DRIFTING, 0.45f);
    }

    @Test void contextualHallucinationIsExternalHallucinationAndTransformations() {
        in.contextualHallucination = 0.5f;
        map();
        expect(Effects.EXTERNAL_HALLUCINATION, 0.5f);
        expect(Effects.TRANSFORMATIONS, 0.5f);
    }

    @Test void superSaturationIsColourEnhancement() {
        in.superSaturation = 0.25f;
        map();
        expect(Effects.COLOUR_ENHANCEMENT, 0.25f);
    }

    @Test void desaturationIsColourSuppression() {
        in.desaturation = 0.65f;
        map();
        expect(Effects.COLOUR_SUPPRESSION, 0.65f);
    }

    @Test void inversionMapsToColourReplacement() {
        in.inversion = 0.4f;
        map();
        expect(Effects.COLOUR_REPLACEMENT, 0.4f);
    }

    @Test void bloomHallucinationIsHazeAndHalfDiffraction() {
        in.bloomHallucination = 0.8f;
        map();
        expect(Effects.VISUAL_HAZE, 0.8f);
        expect(Effects.DIFFRACTION, 0.4f);
    }

    @Test void motionBlurIsTracers() {
        in.motionBlur = 0.55f;
        map();
        expect(Effects.TRACERS, 0.55f);
    }

    @Test void contrastColourAlphaIsColourTintingAndSetsTintRgb() {
        in.tintArgb = 0x80FF8000;
        map();
        expect(Effects.COLOUR_TINTING, 128f / 255f);
        assertEquals(0xFF8000, out.tintRgb());
    }

    @Test void bloomColourAlphaIsDiffraction() {
        in.bloomArgb = 0x40102030;
        map();
        expect(Effects.DIFFRACTION, 64f / 255f);
    }

    @Test void bloomColourAndBloomHallucinationCombine() {
        in.bloomHallucination = 1f;
        in.bloomArgb = 0x80000000;
        map();
        float a = 128f / 255f;
        expect(Effects.DIFFRACTION, 1f - (1f - 0.5f) * (1f - a));
    }

    @Test void alcoholIsNauseaAndDizziness() {
        in.alcohol = 0.5f;
        map();
        expect(Effects.NAUSEA, 0.4f);
        expect(Effects.DIZZINESS, 0.3f);
    }

    @Test void wobblynessAndAlcoholDizzinessCombine() {
        in.alcohol = 0.5f;
        in.viewWobblyness = 0.5f;
        map();
        expect(Effects.DIZZINESS, 1f - (1f - 0.3f) * (1f - 0.5f));
    }

    @Test void warmthScalesByOnePointFifteen() {
        in.warmth = 0.5f;
        map();
        expect(Effects.INCREASED_BODILY_TEMPERATURE, 0.575f);
        in.warmth = 1f;
        map();
        expect(Effects.INCREASED_BODILY_TEMPERATURE, 1f);
    }

    @Test void overlayTintsAreRegisteredPerDrug() {
        assertTrue(LegacyEffectMapping.TINTS.length > 0);
        for (LegacyEffectMapping.Tint tint : LegacyEffectMapping.TINTS) {
            assertTrue(tint.alphaScale() > 0f && tint.alphaCap() > 0f);
        }
    }

    @Tag("alloc") @Test void mapDoesNotAllocate() {
        in.speed = 1.1f;
        in.soundVolume = 0.8f;
        in.alcohol = 0.3f;
        in.warmth = 0.2f;
        in.tintArgb = 0x40FF0000;
        in.bloomArgb = 0x20FFFFFF;
        in.bloomHallucination = 0.5f;
        AllocationProbe.assertNoAllocation("legacy", this::map, 20_000, 100_000);
    }
}
