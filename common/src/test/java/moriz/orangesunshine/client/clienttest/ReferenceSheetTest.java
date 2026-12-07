package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The side-by-side sheet of two game frames and one reference frame (Plan 4 Task 6). */
class ReferenceSheetTest {
    @Test
    void composesThreePanelsAtOneHeightWithSeparators() {
        Image game05 = ImageMetricsTest.flat(200, 100, 0xFFFF0000);
        Image game10 = ImageMetricsTest.flat(400, 200, 0xFF00FF00);
        Image reference = ImageMetricsTest.flat(50, 100, 0xFF0000FF);
        Image sheet = ReferenceSheet.compose(game05, game10, reference, 50);
        // 100 + 4 + 100 + 4 + 25
        assertEquals(233, sheet.width());
        assertEquals(50, sheet.height());
        assertEquals(0xFFFF0000, sheet.argb()[25 * 233 + 50]);
        assertEquals(ReferenceSheet.SEPARATOR, sheet.argb()[25 * 233 + 101]);
        assertEquals(0xFF00FF00, sheet.argb()[25 * 233 + 150]);
        assertEquals(ReferenceSheet.SEPARATOR, sheet.argb()[25 * 233 + 205]);
        assertEquals(0xFF0000FF, sheet.argb()[25 * 233 + 220]);
    }
}
