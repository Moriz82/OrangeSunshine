package moriz.orangesunshine.substance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;

/** FS 3.3 and 4.4: tolerance gain, decay, clamping and cross-tolerance with the shipped files. */
class ToleranceModelTest {
    @Test
    void toleranceHalvesInHalfLife() {
        assertEquals(0.3f, ToleranceModel.decay(0.6f, 1000f, 1000), 1e-4);
    }

    @Test
    void reverseToleranceFloor() {
        float t = 0;
        for (int i = 0; i < 20; i++) {
            t = ToleranceModel.afterDose(t, -0.05f, 3f);
        }
        assertEquals(-0.3f, t, 1e-4);
    }

    @Test
    void doseAddsGainTimesUnitsOverThree() {
        assertEquals(0.6f, ToleranceModel.afterDose(0f, 0.6f, 3f), 1e-6);
        assertEquals(0.4f, ToleranceModel.afterDose(0.1f, 0.6f, 1.5f), 1e-6);
    }

    @Test
    void toleranceCeiling() {
        assertEquals(0.9f, ToleranceModel.afterDose(0.8f, 0.6f, 10f), 1e-6);
    }

    @Test
    void decayWithoutHalfLifeKeepsTheValueAndReverseToleranceDecays() {
        assertEquals(0.5f, ToleranceModel.decay(0.5f, 0f, 1000), 1e-6);
        assertEquals(-0.1f, ToleranceModel.decay(-0.2f, 500f, 500), 1e-6, "reverse tolerance decays toward 0 too");
    }

    /** FS 4.4: an LSD dose gives half its gain to the serotonergic group and to the substances that receive from it. */
    @Test
    void crossToleranceGivesHalfTheGain() {
        SubstanceIndex index = TestSubstances.files("lsd", "psilocybin", "mda", "two_cb", "nicotine", "cocaine");
        float[] tolerance = new float[index.size()];
        ToleranceModel.applyCompletedDose(tolerance, index, index.indexOf(id("lsd")), 3f);
        assertEquals(0.6f, tolerance[index.indexOf(id("lsd"))], 1e-6);
        assertEquals(0.3f, tolerance[index.indexOf(id("psilocybin"))], 1e-6, "same group");
        assertEquals(0.3f, tolerance[index.indexOf(id("mda"))], 1e-6, "mda receives from the serotonergic group");
        assertEquals(0.3f, tolerance[index.indexOf(id("two_cb"))], 1e-6, "two_cb receives from the serotonergic group");
        assertEquals(0f, tolerance[index.indexOf(id("nicotine"))]);
        assertEquals(0f, tolerance[index.indexOf(id("cocaine"))]);
    }

    /** FS 4.4: a receive-only member gives nothing back. */
    @Test
    void receiveOnlyGivesNothingBack() {
        SubstanceIndex index = TestSubstances.files("lsd", "mda", "two_cb");
        float[] tolerance = new float[index.size()];
        ToleranceModel.applyCompletedDose(tolerance, index, index.indexOf(id("two_cb")), 3f);
        assertEquals(0.15f, tolerance[index.indexOf(id("two_cb"))], 1e-6);
        assertEquals(0f, tolerance[index.indexOf(id("lsd"))]);
        assertEquals(0f, tolerance[index.indexOf(id("mda"))]);
    }

    /** FS 3.3 reverse tolerance: kava lowers its own tolerance and half as much for alcohol (same group). */
    @Test
    void kavaReverseToleranceSpreadsToItsGroup() {
        SubstanceIndex index = TestSubstances.files("kava", "alcohol");
        float[] tolerance = new float[index.size()];
        ToleranceModel.applyCompletedDose(tolerance, index, index.indexOf(id("kava")), 6f);
        assertEquals(-0.1f, tolerance[index.indexOf(id("kava"))], 1e-6);
        assertEquals(-0.05f, tolerance[index.indexOf(id("alcohol"))], 1e-6);
    }

    private static Identifier id(String path) {
        return TestSubstances.id(path);
    }
}
