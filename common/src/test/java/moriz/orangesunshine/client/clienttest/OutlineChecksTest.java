package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.client.clienttest.OutlineChecks.Rows;
import org.junit.jupiter.api.Test;

/** The outline check with a whole object and with each defect it must see (ruling P4-R21). */
class OutlineChecksTest {
    private static final int W = 80;
    private static final int H = 60;
    private static final int SKY = 0xFFB0CDFF;
    private static final int RED = 0xFF8E2020;
    private static final int YELLOW = 0xFFE0B020;

    /** A red pillar at x 30 to 49 from row 10 down, in front of the sky. */
    private static int[] pillar() {
        int[] px = new int[W * H];
        java.util.Arrays.fill(px, SKY);
        fill(px, 30, 50, 10, H, RED);
        return px;
    }

    private static void fill(int[] px, int x0, int x1, int y0, int y1, int colour) {
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                px[y * W + x] = colour;
            }
        }
    }

    private static Rows red(int[] shot) {
        return OutlineChecks.compare(new Image(W, H, pillar()), new Image(W, H, shot), OutlineChecks.RED_WOOL, 0, H);
    }

    @Test
    void wholeObjectPasses() {
        Rows same = red(pillar());
        assertEquals(new Rows(50, 0, 0, 1), same);
        assertTrue(same.whole());
    }

    /** A bent, moved and scaled outline is still one run in each row. */
    @Test
    void movedAndBentObjectPasses() {
        int[] px = new int[W * H];
        java.util.Arrays.fill(px, SKY);
        for (int y = 12; y < H; y++) {
            int shift = (int) Math.round(8 * Math.sin(y * 0.2));
            fill(px, 26 + shift, 52 + shift, y, y + 1, RED);
        }
        Rows rows = red(px);
        assertEquals(0, rows.broken());
        assertEquals(2, rows.lost());
        assertTrue(rows.whole());
    }

    @Test
    void holeFails() {
        int[] px = pillar();
        fill(px, 36, 40, 30, 34, SKY);
        assertEquals(new Rows(50, 4, 0, 2), red(px));
        assertFalse(red(px).whole());
    }

    @Test
    void detachedStripFails() {
        int[] px = pillar();
        fill(px, 60, 62, 20, 26, RED);
        assertEquals(6, red(px).broken());
        assertFalse(red(px).whole());
    }

    @Test
    void secondCopyFails() {
        int[] px = pillar();
        fill(px, 5, 25, 10, H, RED);
        assertEquals(50, red(px).broken());
        assertFalse(red(px).whole());
    }

    /** One broken row in 50 is the limit, a second one is over it. */
    @Test
    void limitIsTwoPercentOfTheRows() {
        int[] px = pillar();
        px[20 * W + 40] = SKY;
        assertTrue(red(px).whole());
        px[21 * W + 40] = SKY;
        assertFalse(red(px).whole());
    }

    /** An object of 43 rows, as in the far pose, may break in one row and not in two (ruling P4-R25). */
    @Test
    void smallObjectMayBreakInOneRow() {
        assertTrue(new Rows(43, 1, 0, 2).whole());
        assertFalse(new Rows(43, 2, 0, 2).whole());
        assertTrue(new Rows(206, 4, 0, 2).whole());
        assertFalse(new Rows(206, 5, 0, 2).whole());
    }

    @Test
    void goneObjectFails() {
        int[] px = new int[W * H];
        java.util.Arrays.fill(px, SKY);
        assertEquals(50, red(px).lost());
        assertFalse(red(px).whole());
        // An object that is not in the sober frame cannot pass either.
        Image sky = new Image(W, H, px);
        assertFalse(OutlineChecks.compare(sky, sky, OutlineChecks.RED_WOOL, 0, H).whole());
    }

    @Test
    void coloursAreSeparate() {
        assertTrue(OutlineChecks.RED_WOOL.test(RED));
        assertFalse(OutlineChecks.RED_WOOL.test(YELLOW));
        assertFalse(OutlineChecks.RED_WOOL.test(SKY));
        assertTrue(OutlineChecks.YELLOW_WOOL.test(YELLOW));
        assertFalse(OutlineChecks.YELLOW_WOOL.test(RED));
        assertFalse(OutlineChecks.YELLOW_WOOL.test(SKY));
        // Red wool mixed with grass, as the linear colour tap does at the foot of a pillar in light and in shade.
        assertFalse(OutlineChecks.YELLOW_WOOL.test(0xFF785129));
        assertFalse(OutlineChecks.YELLOW_WOOL.test(0xFF3E2D19));
        assertFalse(OutlineChecks.YELLOW_WOOL.test(0xFF503920));
        // Grass in light and in shade.
        assertFalse(OutlineChecks.YELLOW_WOOL.test(0xFF4F6631));
        assertFalse(OutlineChecks.RED_WOOL.test(0xFF43572A));
    }

    /** Pixels of the near pose: a shaded side must not count as a hole (the first version of this check did that). */
    @Test
    void shadedWoolBelongsToTheObject() {
        assertTrue(OutlineChecks.RED_WOOL.test(0xFF3C0E0E));
        assertTrue(OutlineChecks.YELLOW_WOOL.test(0xFF56400A));
        assertTrue(OutlineChecks.YELLOW_WOOL.test(0xFF665F25));
    }
}
