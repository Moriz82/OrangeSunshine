package moriz.orangesunshine.client.render.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Ruling P4-R15 (3): the object-activation target is the crosshair distance sampled on the CPU, eased per frame with a
 * time constant of 0.3 s. A jump of more than 25 percent fades the breathing out, switches the target and fades it in.
 */
class BreatheTargetTest {
    private final BreatheTarget target = new BreatheTarget();

    @Test
    void noSampleKeepsTheBreathingOff() {
        target.step(Float.NaN, 1 / 60f);
        assertEquals(0f, target.fade());
    }

    @Test
    void firstSampleSetsTheTargetAndFadesIn() {
        target.step(10f, 0.15f);
        assertEquals(10f, target.target());
        assertEquals(0.5f, target.fade(), 1e-6f);
        target.step(10f, 0.15f);
        assertEquals(1f, target.fade(), 1e-6f);
    }

    @Test
    void smallChangesEaseWithTheTimeConstant() {
        target.step(10f, 1f);
        target.step(10f, 1f);
        target.step(11f, 0.1f);
        assertEquals(10f + (float) (1 - Math.exp(-0.1 / 0.3)), target.target(), 1e-5f);
        assertEquals(1f, target.fade());
    }

    @Test
    void aJumpFadesOutSwitchesAndFadesIn() {
        target.step(10f, 1f);
        target.step(10f, 1f);
        target.step(20f, 0.15f);
        assertEquals(10f, target.target(), "the target holds while the breathing fades out");
        assertEquals(0.5f, target.fade(), 1e-6f);
        target.step(20f, 0.15f);
        assertEquals(0f, target.fade(), 1e-6f);
        assertEquals(20f, target.target(), "the target switches at fade 0");
        target.step(20f, 0.15f);
        assertEquals(0.5f, target.fade(), 1e-6f);
        assertEquals(20f, target.target());
    }

    @Test
    void aJumpDownwardAlsoSwitches() {
        target.step(20f, 1f);
        target.step(20f, 1f);
        target.step(3f, 0.3f);
        assertEquals(0f, target.fade(), 1e-6f);
        assertEquals(3f, target.target());
    }

    @Test
    void samplesAreLimitedTo32Blocks() {
        target.step(100f, 1f);
        assertEquals(BreatheTarget.MAX_DISTANCE, target.target());
    }

    @Test
    void resetStartsOver() {
        target.step(10f, 1f);
        target.reset();
        assertEquals(0f, target.fade());
        target.step(30f, 0.15f);
        assertEquals(30f, target.target());
    }
}
