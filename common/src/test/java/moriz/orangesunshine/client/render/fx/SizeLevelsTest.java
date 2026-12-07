package moriz.orangesunshine.client.render.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SizeLevelsTest {
    private final SizeLevels levels = new SizeLevels();

    @Test
    void sizeLevelRateLimited() {
        assertEquals(0.5f, levels.step(SizeLevels.SYM_TILE, 2f, 0.5f), 1e-6f);
        assertEquals(2f, levels.step(SizeLevels.SYM_TILE, 2f, 2f), 1e-6f);
        assertEquals(1.9f, levels.step(SizeLevels.SYM_TILE, 0f, 0.1f), 1e-6f);
    }

    @Test
    void slotsAreIndependent() {
        levels.step(SizeLevels.PATTERN_SIZE, 1f, 1f);
        assertEquals(0f, levels.step(SizeLevels.SHIFT_SCALE, 0f, 0.1f), 1e-6f);
        assertEquals(0.1f, levels.step(SizeLevels.SYM_AXES, 1f, 0.1f), 1e-6f);
        assertEquals(1f, levels.level(SizeLevels.PATTERN_SIZE), 1e-6f);
    }

    @Test
    void zeroStepHoldsLevel() {
        levels.step(SizeLevels.SYM_TILE, 1f, 0.5f);
        assertEquals(0.5f, levels.step(SizeLevels.SYM_TILE, 2f, 0f), 1e-6f);
    }
}
