package moriz.orangesunshine.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    /** Ruling P4-R13: a level row holds its value inside a band and blends from the previous level over 0.05. */
    @Test
    void levelRowHoldsAndBlendsAtBandStarts() {
        float[] row = {0.006f, 0.012f, 0.025f, 0.045f};
        assertEquals(0f, Levels.levelRow(0f, row));
        assertEquals(0f, Levels.levelRow(Float.NaN, row));
        assertEquals(0.003f, Levels.levelRow(0.025f, row), 1e-6f);
        assertEquals(0.006f, Levels.levelRow(0.05f, row), 1e-6f);
        assertEquals(0.006f, Levels.levelRow(0.25f, row), 1e-6f);
        assertEquals(0.009f, Levels.levelRow(0.275f, row), 1e-6f);
        assertEquals(0.012f, Levels.levelRow(0.5f, row), 1e-6f);
        assertEquals(0.045f, Levels.levelRow(0.8f, row), 1e-6f);
        assertEquals(0.045f, Levels.levelRow(1f, row), 1e-6f);
        assertEquals(0.045f, Levels.levelRow(3f, row), 1e-6f);
    }

    /** Library section 1: no visible step at a band edge. A 0.001 step moves a row by at most 0.001 / 0.05 of a level change. */
    @Test
    void levelRowsAreContinuousAcrossEveryBandEdge() {
        float[][] rows = {{0.006f, 0.012f, 0.025f, 0.045f}, {0.008f, 0.02f, 0.05f}, {1f, 2f, 3f, 4f}};
        for (float[] row : rows) {
            float maxChange = row[0];
            for (int k = 1; k < row.length; k++) {
                maxChange = Math.max(maxChange, Math.abs(row[k] - row[k - 1]));
            }
            float bound = maxChange * (0.001f / Levels.LEVEL_BLEND) * 1.01f + 1e-6f;
            for (int k = 0; k < row.length; k++) {
                float edge = (float) k / row.length;
                for (float i = Math.max(0f, edge - 0.002f); i <= edge + 0.002f; i += 0.0005f) {
                    float jump = Math.abs(Levels.levelRow(i + 0.001f, row) - Levels.levelRow(i, row));
                    assertTrue(jump <= bound, "row " + java.util.Arrays.toString(row) + " jumps " + jump + " at " + i);
                }
            }
        }
    }
}
