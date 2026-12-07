package moriz.orangesunshine.client.render.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WorldLatticeTest {
    @Test
    void everyWorldPeriodDividesWrap() {
        for (double period : WorldLattice.PERIODS) {
            double n = WorldLattice.WORLD_WRAP / period;
            assertEquals(Math.rint(n), n, 1e-9, "period " + period);
        }
    }

    @Test
    void listsTheLibraryPeriods() {
        // Library section 4.2: mirror 3, 2.5, 2; patterning 6, 5, 4; colour-shift noise 6, 4; drifting 0.6, 4.
        for (double expected : new double[] {3, 2.5, 2, 6, 5, 4, 0.6}) {
            boolean found = false;
            for (double period : WorldLattice.PERIODS) {
                found |= period == expected;
            }
            assertTrue(found, "missing period " + expected);
        }
    }
}
