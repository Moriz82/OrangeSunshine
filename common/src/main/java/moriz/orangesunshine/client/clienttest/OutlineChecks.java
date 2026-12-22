package moriz.orangesunshine.client.clienttest;

import java.util.function.IntPredicate;

/**
 * The outline check of the displacement terms (ruling P4-R21). In a sober frame every row that crosses a solid object
 * holds one run of the object's colour. A tear, a hole, a second copy and a detached strip each split that run or add
 * another one, so a row with more runs than the sober frame shows a broken outline.
 * Pure Java on {@link Image} pixels, so the unit tests prove it with negative controls. Test code only.
 */
public final class OutlineChecks {
    /**
     * The largest share of the crossed rows that may have more runs than the sober frame. One row is always allowed
     * (ruling P4-R25): a far object crosses about 40 rows, so the share alone would allow none.
     */
    static final double MAX_BROKEN_SHARE = 0.02;
    /** The largest share of the crossed rows that may have lost the object (its top may move down a little). */
    static final double MAX_LOST_SHARE = 0.1;

    /** Red wool in day light, down to the darkest corner of a shaded side. */
    static final IntPredicate RED_WOOL = p -> r(p) > 40 && r(p) > 2 * g(p) && r(p) > 2 * b(p);
    /**
     * Yellow wool in day light, down to the darkest corner of a shaded side, and its border pixels mixed with grass (gold
     * blocks match). Grass is greener, and red wool mixed with grass has less green or more blue.
     */
    static final IntPredicate YELLOW_WOOL =
            p -> r(p) > 60 && 100 * g(p) > 70 * r(p) && 100 * g(p) < 115 * r(p) && 100 * b(p) < 38 * r(p);

    private OutlineChecks() {
    }

    /**
     * The rows of one object. {@code crossed} is the number of rows that hold its colour in the sober frame,
     * {@code broken} how many of them have more runs in the shot, {@code lost} how many have none, and
     * {@code mostRuns} the largest run count of the shot.
     */
    public record Rows(int crossed, int broken, int lost, int mostRuns) {
        boolean whole() {
            return crossed > 0 && broken <= Math.max(1, MAX_BROKEN_SHARE * crossed) && lost <= MAX_LOST_SHARE * crossed;
        }
    }

    /** Compares the runs of {@code colour} in the rows {@code top} (inclusive) to {@code bottom} (exclusive). */
    public static Rows compare(Image sober, Image shot, IntPredicate colour, int top, int bottom) {
        if (sober.width() != shot.width() || sober.height() != shot.height()) {
            throw new IllegalArgumentException("the shots differ in size");
        }
        int crossed = 0;
        int broken = 0;
        int lost = 0;
        int most = 0;
        for (int y = top; y < bottom; y++) {
            int before = runs(sober, colour, y);
            if (before == 0) {
                continue;
            }
            int after = runs(shot, colour, y);
            crossed++;
            broken += after > before ? 1 : 0;
            lost += after == 0 ? 1 : 0;
            most = Math.max(most, after);
        }
        return new Rows(crossed, broken, lost, most);
    }

    /** The number of separate runs of {@code colour} in row {@code y}. */
    static int runs(Image image, IntPredicate colour, int y) {
        int n = 0;
        boolean in = false;
        for (int x = 0; x < image.width(); x++) {
            boolean now = colour.test(image.pixel(x, y));
            n += now && !in ? 1 : 0;
            in = now;
        }
        return n;
    }

    private static int r(int p) {
        return p >> 16 & 0xFF;
    }

    private static int g(int p) {
        return p >> 8 & 0xFF;
    }

    private static int b(int p) {
        return p & 0xFF;
    }
}
