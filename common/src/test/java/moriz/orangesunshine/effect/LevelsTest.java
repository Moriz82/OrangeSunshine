package moriz.orangesunshine.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Library section 4.1: {@link Levels#tune} and {@link Levels#sizeLevel}. */
class LevelsTest {
    @Test
    void tuneAmountAndShape() {
        assertEquals(0.1f, Levels.tune(0.125f, 0.2f, 0.35f, 0.55f, true), 1e-6f);
        assertEquals(0.22f, Levels.tune(0.1f, 0.22f, 0.18f, 0.12f, false), 1e-6f);
        assertEquals(0.15f, Levels.tune(0.75f, 0.22f, 0.18f, 0.12f, false), 1e-6f);
    }

    @Test
    void tuneHitsThePointsAndClamps() {
        assertEquals(0f, Levels.tune(0f, 0.2f, 0.35f, 0.55f, true));
        assertEquals(0.2f, Levels.tune(0f, 0.2f, 0.35f, 0.55f, false));
        assertEquals(0.2f, Levels.tune(0.25f, 0.2f, 0.35f, 0.55f, true), 1e-6f);
        assertEquals(0.35f, Levels.tune(0.5f, 0.2f, 0.35f, 0.55f, true), 1e-6f);
        assertEquals(0.275f, Levels.tune(0.375f, 0.2f, 0.35f, 0.55f, true), 1e-6f);
        assertEquals(0.55f, Levels.tune(1f, 0.2f, 0.35f, 0.55f, true), 1e-6f);
        assertEquals(0.55f, Levels.tune(3f, 0.2f, 0.35f, 0.55f, false), 1e-6f);
        assertEquals(0f, Levels.tune(-1f, 0.2f, 0.35f, 0.55f, true));
        assertEquals(0f, Levels.tune(Float.NaN, 0.2f, 0.35f, 0.55f, true));
        assertEquals(0.2f, Levels.tune(Float.NaN, 0.2f, 0.35f, 0.55f, false));
    }

    @Test
    void sizeLevelSteps() {
        assertEquals(0f, Levels.sizeLevel(0.2f));
        assertEquals(0.5f, Levels.sizeLevel(0.375f), 1e-6f);
        assertEquals(1f, Levels.sizeLevel(0.5f), 1e-6f);
        assertEquals(1.5f, Levels.sizeLevel(0.75f), 1e-6f);
        assertEquals(2f, Levels.sizeLevel(1f), 1e-6f);
    }

    @Test
    void sizeLevelClamps() {
        assertEquals(0f, Levels.sizeLevel(0.25f));
        assertEquals(0f, Levels.sizeLevel(-1f));
        assertEquals(0f, Levels.sizeLevel(Float.NaN));
        assertEquals(2f, Levels.sizeLevel(4f));
    }
}
