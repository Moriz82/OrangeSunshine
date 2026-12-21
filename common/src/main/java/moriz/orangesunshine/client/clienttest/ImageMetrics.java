package moriz.orangesunshine.client.clienttest;

/**
 * Image measurements of the effect screenshot harness (Plan 4 Task 6, {@code docs/effect-library.md} section 4.4).
 * Channels are the stored (gamma-encoded) values scaled to 0 to 1. Luminance is the Rec. 709 luma of those values,
 * as in {@code ScreenshotChecks}. Every comparison needs two images of one size.
 */
public final class ImageMetrics {
    /** The structure grid of {@link #structureCorrelation}: 24 x 14 cells. */
    public static final int CELLS_X = 24;
    public static final int CELLS_Y = 14;
    /** The largest cell shift that {@link #structureCorrelation} searches, in x and in y. */
    public static final int MAX_SHIFT = 2;
    /** A bin of {@link #distinctColours} counts when it holds at least this share of the pixels. */
    public static final double MIN_BIN_SHARE = 0.005;

    private ImageMetrics() {
    }

    /** Luminance of one ARGB pixel, 0 to 1. */
    public static double luminance(int argb) {
        return (0.2126 * (argb >> 16 & 0xFF) + 0.7152 * (argb >> 8 & 0xFF) + 0.0722 * (argb & 0xFF)) / 255.0;
    }

    /** Mean squared difference over every pixel and the three colour channels, 0 to 1. */
    public static double mse(Image a, Image b) {
        sameSize(a, b);
        return regionMse(a, b, 0, 0, a.width(), a.height());
    }

    /** {@link #mse} over the rectangle from ({@code x}, {@code y}) of size {@code w} x {@code h}. */
    public static double regionMse(Image a, Image b, int x, int y, int w, int h) {
        sameSize(a, b);
        if (x < 0 || y < 0 || w <= 0 || h <= 0 || x + w > a.width() || y + h > a.height()) {
            throw new IllegalArgumentException("region " + x + "," + y + " " + w + "x" + h + " outside " + a.width() + "x" + a.height());
        }
        double sum = 0;
        for (int yy = y; yy < y + h; yy++) {
            int row = yy * a.width();
            for (int xx = x; xx < x + w; xx++) {
                sum += pixelSquaredError(a.argb()[row + xx], b.argb()[row + xx]);
            }
        }
        return sum / ((double) w * h * 3);
    }

    /** {@link #mse} over the pixels whose {@code mask} entry is true, 0 when none is. */
    public static double maskedMse(Image a, Image b, boolean[] mask) {
        sameSize(a, b);
        if (mask.length != a.argb().length) {
            throw new IllegalArgumentException("mask of " + mask.length + " for " + a.argb().length + " pixels");
        }
        double sum = 0;
        long count = 0;
        for (int i = 0; i < mask.length; i++) {
            if (mask[i]) {
                sum += pixelSquaredError(a.argb()[i], b.argb()[i]);
                count++;
            }
        }
        return count == 0 ? 0 : sum / (count * 3.0);
    }

    /** The mean luminance of the {@code side} x {@code side} patch at the image centre. */
    public static double centreLuminance(Image img, int side) {
        int x0 = (img.width() - side) / 2;
        int y0 = (img.height() - side) / 2;
        double sum = 0;
        for (int y = y0; y < y0 + side; y++) {
            for (int x = x0; x < x0 + side; x++) {
                sum += luminance(img.pixel(x, y));
            }
        }
        return sum / ((double) side * side);
    }

    public static double meanLuminance(Image img) {
        double sum = 0;
        for (int p : img.argb()) {
            sum += luminance(p);
        }
        return sum / img.argb().length;
    }

    /** Population standard deviation of the luminance. */
    public static double lumaStd(Image img) {
        double mean = meanLuminance(img);
        double sum = 0;
        for (int p : img.argb()) {
            double d = luminance(p) - mean;
            sum += d * d;
        }
        return Math.sqrt(sum / img.argb().length);
    }

    /**
     * Mean luminance of an {@code n} x {@code n} grid of equal cells into {@code out} (row by row, length
     * {@code n * n}). Cell {@code k} spans the pixels from {@code k * size / n} to {@code (k + 1) * size / n}.
     */
    public static void regionMeans(Image img, int n, float[] out) {
        double[] cells = cellMeans(img, n, n);
        if (out.length < n * n) {
            throw new IllegalArgumentException("out has " + out.length + " entries, needs " + n * n);
        }
        for (int i = 0; i < n * n; i++) {
            out[i] = (float) cells[i];
        }
    }

    /** Population standard deviation of the {@code n} x {@code n} {@link #regionMeans}. */
    public static double blockMeanStd(Image img, int n) {
        return std(cellMeans(img, n, n));
    }

    /** Share of pixels with luminance of at least {@code threshold}. */
    public static double brightShare(Image img, float threshold) {
        long count = 0;
        for (int p : img.argb()) {
            if (luminance(p) >= threshold) {
                count++;
            }
        }
        return (double) count / img.argb().length;
    }

    /**
     * Quantises each channel to {@code q} levels and counts the {@code q}^3 bins that hold at least
     * {@link #MIN_BIN_SHARE} of the pixels.
     */
    public static int distinctColours(Image img, int q) {
        if (q < 1 || q > 256) {
            throw new IllegalArgumentException("q " + q);
        }
        int[] bins = new int[q * q * q];
        for (int p : img.argb()) {
            int r = (p >> 16 & 0xFF) * q / 256;
            int g = (p >> 8 & 0xFF) * q / 256;
            int b = (p & 0xFF) * q / 256;
            bins[(r * q + g) * q + b]++;
        }
        double min = MIN_BIN_SHARE * img.argb().length;
        int count = 0;
        for (int bin : bins) {
            if (bin > 0 && bin >= min) {
                count++;
            }
        }
        return count;
    }

    /**
     * Library section 4.4: both images to luminance, box-downsampled to {@value #CELLS_X} x {@value #CELLS_Y} cells,
     * Sobel gradient magnitude per cell (edge cells repeat the border), then the largest Pearson correlation of the
     * two gradient grids over integer cell shifts of up to {@value #MAX_SHIFT} in x and in y (overlap only). A shift
     * where either grid is constant counts 0, so a zero-gradient image gives 0. The result is at most 1.
     */
    public static double structureCorrelation(Image a, Image b) {
        double[] ga = sobel(cellMeans(a, CELLS_X, CELLS_Y));
        double[] gb = sobel(cellMeans(b, CELLS_X, CELLS_Y));
        double best = 0;
        boolean any = false;
        for (int dy = -MAX_SHIFT; dy <= MAX_SHIFT; dy++) {
            for (int dx = -MAX_SHIFT; dx <= MAX_SHIFT; dx++) {
                double c = shiftedPearson(ga, gb, dx, dy);
                if (!any || c > best) {
                    best = c;
                    any = true;
                }
            }
        }
        return Math.min(1.0, best);
    }

    // Helpers

    private static void sameSize(Image a, Image b) {
        if (a.width() != b.width() || a.height() != b.height()) {
            throw new IllegalArgumentException("images of " + a.width() + "x" + a.height() + " and " + b.width() + "x" + b.height());
        }
    }

    private static double pixelSquaredError(int p, int q) {
        double dr = ((p >> 16 & 0xFF) - (q >> 16 & 0xFF)) / 255.0;
        double dg = ((p >> 8 & 0xFF) - (q >> 8 & 0xFF)) / 255.0;
        double db = ((p & 0xFF) - (q & 0xFF)) / 255.0;
        return dr * dr + dg * dg + db * db;
    }

    /** Mean luminance of a {@code nx} x {@code ny} grid of equal cells, row by row. */
    private static double[] cellMeans(Image img, int nx, int ny) {
        int w = img.width();
        int h = img.height();
        if (nx > w || ny > h) {
            throw new IllegalArgumentException("grid " + nx + "x" + ny + " on " + w + "x" + h);
        }
        double[] sums = new double[nx * ny];
        int[] counts = new int[nx * ny];
        int[] cellX = new int[w];
        for (int x = 0; x < w; x++) {
            cellX[x] = (int) ((long) x * nx / w);
        }
        for (int y = 0; y < h; y++) {
            int row = (int) ((long) y * ny / h) * nx;
            for (int x = 0; x < w; x++) {
                int cell = row + cellX[x];
                sums[cell] += luminance(img.argb()[y * w + x]);
                counts[cell]++;
            }
        }
        for (int i = 0; i < sums.length; i++) {
            sums[i] /= counts[i];
        }
        return sums;
    }

    private static double[] sobel(double[] cells) {
        double[] out = new double[CELLS_X * CELLS_Y];
        for (int y = 0; y < CELLS_Y; y++) {
            for (int x = 0; x < CELLS_X; x++) {
                double gx = at(cells, x + 1, y - 1) + 2 * at(cells, x + 1, y) + at(cells, x + 1, y + 1)
                        - at(cells, x - 1, y - 1) - 2 * at(cells, x - 1, y) - at(cells, x - 1, y + 1);
                double gy = at(cells, x - 1, y + 1) + 2 * at(cells, x, y + 1) + at(cells, x + 1, y + 1)
                        - at(cells, x - 1, y - 1) - 2 * at(cells, x, y - 1) - at(cells, x + 1, y - 1);
                out[y * CELLS_X + x] = Math.sqrt(gx * gx + gy * gy);
            }
        }
        return out;
    }

    private static double at(double[] cells, int x, int y) {
        return cells[Math.clamp(y, 0, CELLS_Y - 1) * CELLS_X + Math.clamp(x, 0, CELLS_X - 1)];
    }

    /** Pearson correlation of {@code a(x, y)} with {@code b(x + dx, y + dy)} over the overlap, 0 if either is constant. */
    private static double shiftedPearson(double[] a, double[] b, int dx, int dy) {
        int x0 = Math.max(0, -dx);
        int x1 = Math.min(CELLS_X, CELLS_X - dx);
        int y0 = Math.max(0, -dy);
        int y1 = Math.min(CELLS_Y, CELLS_Y - dy);
        int n = (x1 - x0) * (y1 - y0);
        double ma = 0;
        double mb = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                ma += a[y * CELLS_X + x];
                mb += b[(y + dy) * CELLS_X + x + dx];
            }
        }
        ma /= n;
        mb /= n;
        double cov = 0;
        double va = 0;
        double vb = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                double da = a[y * CELLS_X + x] - ma;
                double db = b[(y + dy) * CELLS_X + x + dx] - mb;
                cov += da * db;
                va += da * da;
                vb += db * db;
            }
        }
        // Constant within rounding: no structure.
        if (va <= 1e-18 || vb <= 1e-18) {
            return 0;
        }
        return cov / Math.sqrt(va * vb);
    }

    private static double std(double[] values) {
        double mean = 0;
        for (double v : values) {
            mean += v;
        }
        mean /= values.length;
        double sum = 0;
        for (double v : values) {
            sum += (v - mean) * (v - mean);
        }
        return Math.sqrt(sum / values.length);
    }
}
