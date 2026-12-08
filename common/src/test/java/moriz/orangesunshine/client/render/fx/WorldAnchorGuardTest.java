package moriz.orangesunshine.client.render.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.effect.TestFrames;
import org.junit.jupiter.api.Test;

/** Ruling P4-R9 C12 and library section 1 (camera motion): the symmetry fade under camera motion. */
class WorldAnchorGuardTest {
    private final WorldAnchorGuard guard = new WorldAnchorGuard();
    private final EffectFrame f = TestFrames.sober();

    private float step(float speed, float turnRate, float dt, float period) {
        TestFrames.frameSeconds(f, dt);
        f.setView(512f, speed, turnRate);
        return guard.factor(f, period, WorldAnchorGuard.SYMMETRY);
    }

    @Test
    void standingStillKeepsTheTiling() {
        assertEquals(1f, step(0f, 0f, 1 / 60f, 2f), 1e-6f);
    }

    @Test
    void fallsAtMostTwoPerSecond() {
        assertEquals(1f - 2f / 60f, step(21.6f, 0f, 1 / 60f, 2f), 1e-6f);
        assertEquals(1f - 2f / 60f - 0.2f, step(21.6f, 0f, 0.1f, 2f), 1e-6f);
        assertEquals(0f, step(21.6f, 0f, 1f, 2f), 1e-6f);
    }

    @Test
    void risesAtMostHalfPerSecond() {
        step(21.6f, 0f, 1f, 2f);
        assertEquals(0.25f, step(0f, 0f, 0.5f, 2f), 1e-6f);
        assertEquals(1f, step(0f, 0f, 2f, 2f), 1e-6f);
    }

    @Test
    void targetFollowsTheLibraryFormula() {
        // Walking at 4.3 blocks per second on the 1.0 tile (period 2): 1 - smoothstep(2, 3, 2.15).
        float s = 0.15f * 0.15f * (3 - 2 * 0.15f);
        for (int n = 0; n < 600; n++) {
            step(4.3f, 0f, 1 / 60f, 2f);
        }
        assertEquals(1f - s, step(4.3f, 0f, 1 / 60f, 2f), 1e-5f);
        // A turn counts 8 blocks per radian: 0.3 rad/s on the 1.5 tile (period 3) is 2.4 / 3 = 0.8, below 2.
        assertEquals(1f, step(0f, 0.3f, 10f, 3f), 1e-6f);
        // 0.9 rad/s on the same tile is 7.2 / 3 = 2.4.
        float s2 = 0.4f * 0.4f * (3 - 2 * 0.4f);
        assertEquals(1f - s2, step(0f, 0.9f, 10f, 3f), 1e-5f);
    }

    @Test
    void zeroStepHolds() {
        step(21.6f, 0f, 0.25f, 2f);
        assertEquals(0.5f, step(0f, 0f, 0f, 2f), 1e-6f);
    }
}
