package moriz.orangesunshine.client.clienttest;

/**
 * World-anchoring checks of surface terms by block matching (review I17 and M12, ruling P4-R15 6). Each check takes
 * four shots: sober and drugged at pose A, then drugged and sober at pose B after a turn or a move. The sober pair
 * gives the motion of the scene (which pixel at B shows the world point of which pixel at A). A world-anchored term
 * at B matches its own state at A moved by that motion ({@code moved}), a screen-anchored one matches its state at
 * the same pixel ({@code still}). A check passes when {@code moved < 0.5 * still}. The warp check uses the median
 * squared error over the grid points, the recolour check the mean over the pixels.
 * <ul>
 * <li>{@link #warp}: for displacement terms (drifting). The displacement field of each pose is measured by block
 * matching the drugged shot against the sober one.</li>
 * <li>{@link #recolour}: for lattice terms (symmetry, patterning). The residual (drugged minus sober) of each pose
 * is compared pixel by pixel.</li>
 * </ul>
 * Pure Java on {@link Image} pixels, so the unit tests prove each check with negative controls. Test code only.
 */
public final class AnchorChecks {
    /** Grid step and block half size of the fine match, in pixels. */
    static final int STEP = 12;
    static final int HALF = 6;
    /** The coarse level is 4 times smaller, so a search radius of R pixels costs R / 4 there. */
    static final int COARSE = 4;
    static final int COARSE_HALF = 2;
    /** The fine search radius around the coarse result. */
    static final int FINE_RADIUS = 5;
    /** A block needs this luminance variance (0 to 1 squared) to be matched, and a match residual below this share of it. */
    static final double MIN_VARIANCE = 4e-4;
    static final double MAX_RESIDUAL_SHARE = 0.35;
    /** A check needs at least this many matched grid points. */
    static final int MIN_POINTS = 30;

    private AnchorChecks() {
    }

    /** The result of a check: the two errors, the number of grid points or pixels compared, and the verdict. */
    public record Result(double moved, double still, int points) {
        public boolean anchored() {
            return points >= MIN_POINTS && moved < 0.5 * still;
        }
    }

    /**
     * A displacement field on a grid of {@link #STEP} pixels: at each valid point {@code moved(x) = base(x + d(x))}.
     */
    public record Field(int width, int height, int cols, int rows, float[] dx, float[] dy, boolean[] valid) {
        int x(int col) {
            return HALF + col * STEP;
        }

        int y(int row) {
            return HALF + row * STEP;
        }

        /** The index of the grid point nearest to (x, y), or -1 outside the grid. */
        int nearest(double x, double y) {
            int c = (int) Math.round((x - HALF) / STEP);
            int r = (int) Math.round((y - HALF) / STEP);
            return c < 0 || r < 0 || c >= cols || r >= rows ? -1 : r * cols + c;
        }
    }

    /**
     * A displacement term: {@code a0, a} sober and drugged at pose A, {@code b, b0} drugged and sober at pose B.
     * {@code motionRadius} bounds the scene motion between the poses and {@code warpRadius} the displacement, in px.
     */
    public static Result warp(Image a0, Image a, Image b0, Image b, int motionRadius, int warpRadius) {
        Field motion = match(b0, a0, motionRadius);
        Field fieldA = match(a, a0, warpRadius);
        Field fieldB = match(b, b0, warpRadius);
        double[] moved = new double[fieldB.valid().length];
        double[] still = new double[fieldB.valid().length];
        int n = 0;
        for (int i = 0; i < fieldB.valid().length; i++) {
            if (!fieldB.valid()[i] || !motion.valid()[i] || !fieldA.valid()[i]) {
                continue;
            }
            int col = i % fieldB.cols();
            int row = i / fieldB.cols();
            int j = fieldA.nearest(fieldB.x(col) + motion.dx()[i], fieldB.y(row) + motion.dy()[i]);
            if (j < 0 || !fieldA.valid()[j]) {
                continue;
            }
            moved[n] = sq(fieldB.dx()[i] - fieldA.dx()[j]) + sq(fieldB.dy()[i] - fieldA.dy()[j]);
            still[n] = sq(fieldB.dx()[i] - fieldA.dx()[i]) + sq(fieldB.dy()[i] - fieldA.dy()[i]);
            n++;
        }
        // Medians: a wrong match on a repeating block texture gives a few errors of 10 to 20 pixels that would decide a mean.
        return n == 0 ? new Result(0, 0, 0) : new Result(median(moved, n), median(still, n), n);
    }

    private static double median(double[] values, int n) {
        double[] v = java.util.Arrays.copyOf(values, n);
        java.util.Arrays.sort(v);
        return n % 2 == 1 ? v[n / 2] : 0.5 * (v[n / 2 - 1] + v[n / 2]);
    }

    /** A recolouring term: the residuals of the two poses compared through the scene motion of the sober pair. */
    public static Result recolour(Image a0, Image a, Image b0, Image b, int motionRadius) {
        Field motion = match(b0, a0, motionRadius);
        int w = a.width();
        double moved = 0;
        double still = 0;
        int n = 0;
        for (int i = 0; i < motion.valid().length; i++) {
            if (!motion.valid()[i]) {
                continue;
            }
            int cx = motion.x(i % motion.cols());
            int cy = motion.y(i / motion.cols());
            int mx = Math.round(motion.dx()[i]);
            int my = Math.round(motion.dy()[i]);
            for (int y = cy - HALF; y < cy + HALF; y++) {
                for (int x = cx - HALF; x < cx + HALF; x++) {
                    int sx = x + mx;
                    int sy = y + my;
                    if (sx < 0 || sy < 0 || sx >= w || sy >= a.height()) {
                        continue;
                    }
                    double rb = residual(b, b0, x, y);
                    moved += sq(rb - residual(a, a0, sx, sy));
                    still += sq(rb - residual(a, a0, x, y));
                    n++;
                }
            }
        }
        return n == 0 ? new Result(0, 0, 0) : new Result(moved / n, still / n, n / (STEP * STEP));
    }

    /** The per-channel residual {@code p - q} at (x, y), summed over r, g and b, 0 to 1 per channel. */
    private static double residual(Image p, Image q, int x, int y) {
        int u = p.pixel(x, y);
        int v = q.pixel(x, y);
        return (((u >> 16 & 0xFF) - (v >> 16 & 0xFF)) + ((u >> 8 & 0xFF) - (v >> 8 & 0xFF)) + ((u & 0xFF) - (v & 0xFF))) / 255.0;
    }

    /**
     * The field {@code d} with {@code moved(x) = base(x + d(x))}, at most {@code radius} pixels long: a full search at a
     * quarter of the size, then a search of {@link #FINE_RADIUS} pixels around it at full size. A grid point is valid
     * when its block has texture, its best match is clear and the source block lies inside the frame.
     */
    public static Field match(Image moved, Image base, int radius) {
        int w = moved.width();
        int h = moved.height();
        float[] lm = luma(moved);
        float[] lb = luma(base);
        int cw = w / COARSE;
        int ch = h / COARSE;
        float[] cm = down(lm, w, h);
        float[] cb = down(lb, w, h);
        int coarseRadius = radius / COARSE + 1;
        // A block spans HALF pixels on each side of its centre, so the last centre is at most w - 1 - HALF.
        int cols = (w - 1 - 2 * HALF) / STEP + 1;
        int rows = (h - 1 - 2 * HALF) / STEP + 1;
        float[] dx = new float[cols * rows];
        float[] dy = new float[cols * rows];
        boolean[] valid = new boolean[cols * rows];
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int i = row * cols + col;
                int x = HALF + col * STEP;
                int y = HALF + row * STEP;
                double variance = variance(lm, w, x, y, HALF);
                if (variance < MIN_VARIANCE) {
                    continue;
                }
                int cx = x / COARSE;
                int cy = y / COARSE;
                double best = Double.MAX_VALUE;
                int bx = 0;
                int by = 0;
                for (int vy = -coarseRadius; vy <= coarseRadius; vy++) {
                    for (int vx = -coarseRadius; vx <= coarseRadius; vx++) {
                        double e = ssd(cm, cb, cw, ch, cx, cy, vx, vy, COARSE_HALF, best);
                        if (e < best) {
                            best = e;
                            bx = vx;
                            by = vy;
                        }
                    }
                }
                best = Double.MAX_VALUE;
                int fx = 0;
                int fy = 0;
                for (int vy = by * COARSE - FINE_RADIUS; vy <= by * COARSE + FINE_RADIUS; vy++) {
                    for (int vx = bx * COARSE - FINE_RADIUS; vx <= bx * COARSE + FINE_RADIUS; vx++) {
                        if (Math.abs(vx) > radius || Math.abs(vy) > radius) {
                            continue;
                        }
                        double e = ssd(lm, lb, w, h, x, y, vx, vy, HALF, best);
                        if (e < best) {
                            best = e;
                            fx = vx;
                            fy = vy;
                        }
                    }
                }
                int area = (2 * HALF + 1) * (2 * HALF + 1);
                if (best == Double.MAX_VALUE || best / area > MAX_RESIDUAL_SHARE * variance) {
                    continue;
                }
                dx[i] = fx;
                dy[i] = fy;
                valid[i] = true;
            }
        }
        return new Field(w, h, cols, rows, dx, dy, valid);
    }

    /** The sum of squared differences of the block at (x, y) in {@code m} and at (x + vx, y + vy) in {@code b}. */
    private static double ssd(float[] m, float[] b, int w, int h, int x, int y, int vx, int vy, int half, double stop) {
        int sx = x + vx;
        int sy = y + vy;
        if (sx - half < 0 || sy - half < 0 || sx + half >= w || sy + half >= h || x - half < 0 || y - half < 0
                || x + half >= w || y + half >= h) {
            return Double.MAX_VALUE;
        }
        double e = 0;
        for (int dy = -half; dy <= half; dy++) {
            int rm = (y + dy) * w + x;
            int rb = (sy + dy) * w + sx;
            for (int dx = -half; dx <= half; dx++) {
                double d = m[rm + dx] - b[rb + dx];
                e += d * d;
            }
            if (e >= stop) {
                return e;
            }
        }
        return e;
    }

    private static double variance(float[] l, int w, int x, int y, int half) {
        double sum = 0;
        double sum2 = 0;
        int n = 0;
        for (int dy = -half; dy <= half; dy++) {
            for (int dx = -half; dx <= half; dx++) {
                double v = l[(y + dy) * w + x + dx];
                sum += v;
                sum2 += v * v;
                n++;
            }
        }
        double mean = sum / n;
        return sum2 / n - mean * mean;
    }

    static float[] luma(Image img) {
        int[] px = img.argb();
        float[] out = new float[px.length];
        for (int i = 0; i < px.length; i++) {
            out[i] = (float) ImageMetrics.luminance(px[i]);
        }
        return out;
    }

    /** The {@link #COARSE} times smaller box average. */
    private static float[] down(float[] l, int w, int h) {
        int cw = w / COARSE;
        int ch = h / COARSE;
        float[] out = new float[cw * ch];
        for (int y = 0; y < ch; y++) {
            for (int x = 0; x < cw; x++) {
                float s = 0;
                for (int dy = 0; dy < COARSE; dy++) {
                    for (int dx = 0; dx < COARSE; dx++) {
                        s += l[(y * COARSE + dy) * w + x * COARSE + dx];
                    }
                }
                out[y * cw + x] = s / (COARSE * COARSE);
            }
        }
        return out;
    }

    private static double sq(double v) {
        return v * v;
    }
}
