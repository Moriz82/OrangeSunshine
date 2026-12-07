package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

/** Plan 4 Task 6: the image metrics of the effect screenshot harness (library section 4.4). */
class ImageMetricsTest {
    private static final int W = 854;
    private static final int H = 480;

    @Test
    void identicalImagesHaveZeroMse() {
        Image img = scene();
        assertEquals(0.0, ImageMetrics.mse(img, copy(img)));
    }

    @Test
    void invertedImageHasLargeMse() {
        Image img = scene();
        assertTrue(ImageMetrics.mse(img, inverted(img)) > 0.3, () -> "mse " + ImageMetrics.mse(img, inverted(img)));
    }

    @Test
    void mseRejectsDifferentSizes() {
        assertThrows(IllegalArgumentException.class, () -> ImageMetrics.mse(flat(4, 4, 0xFF000000), flat(4, 5, 0xFF000000)));
    }

    @Test
    void whiteHasLuminanceOne() {
        assertEquals(1.0, ImageMetrics.meanLuminance(flat(W, H, 0xFFFFFFFF)), 1e-9);
        assertEquals(0.0, ImageMetrics.meanLuminance(flat(W, H, 0xFF000000)), 1e-9);
    }

    @Test
    void lumaStdOfFlatIsZeroAndOfHalvesIsHalf() {
        assertEquals(0.0, ImageMetrics.lumaStd(flat(W, H, 0xFF808080)), 1e-9);
        assertEquals(0.5, ImageMetrics.lumaStd(leftBlackRightWhite()), 1e-9);
    }

    @Test
    void structureCorrelationOfAnImageWithItselfIsOne() {
        Image img = scene();
        assertEquals(1.0, ImageMetrics.structureCorrelation(img, img), 1e-9);
    }

    @Test
    void structureCorrelationWithAZeroGradientImageIsZero() {
        Image img = scene();
        double c = ImageMetrics.structureCorrelation(img, flat(W, H, 0xFF808080));
        assertFalse(Double.isNaN(c));
        assertEquals(0.0, c);
        assertEquals(0.0, ImageMetrics.structureCorrelation(flat(W, H, 0xFF808080), flat(W, H, 0xFF202020)));
    }

    @Test
    void shiftSearchAbsorbsATenthOfTheHeight() {
        Image img = scene();
        double c = ImageMetrics.structureCorrelation(img, shiftedBy(img, Math.round(0.1f * H)));
        assertTrue(c >= 0.9, () -> "structureCorrelation after a 0.1 h shift " + c);
    }

    @Test
    void scaledSceneLosesStructure() {
        Image img = scene();
        double c = ImageMetrics.structureCorrelation(img, scaledAboutCentre(img, 0.55f));
        assertTrue(c < 0.5, () -> "structureCorrelation after scaling to 0.55 " + c);
    }

    @Test
    void noiseHasNoStructureInCommon() {
        Image img = scene();
        double c = ImageMetrics.structureCorrelation(img, noise(W, H, 1));
        assertTrue(c < 0.15, () -> "structureCorrelation with noise " + c);
    }

    @Test
    void blockMeanStdOfFlatIsZero() {
        assertEquals(0.0, ImageMetrics.blockMeanStd(flat(W, H, 0xFF6040A0), 8), 1e-9);
    }

    @Test
    void blockMeanStdOfHalvesIsHalf() {
        assertEquals(0.5, ImageMetrics.blockMeanStd(leftBlackRightWhite(), 2), 1e-9);
    }

    @Test
    void regionMeansAreCellMeans() {
        float[] out = new float[4];
        ImageMetrics.regionMeans(leftBlackRightWhite(), 2, out);
        assertEquals(0f, out[0], 1e-6f);
        assertEquals(1f, out[1], 1e-6f);
        assertEquals(0f, out[2], 1e-6f);
        assertEquals(1f, out[3], 1e-6f);
    }

    @Test
    void distinctColoursCountsSixBands() {
        int[] colours = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00, 0xFF000000, 0xFFFFFFFF};
        int[] argb = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                argb[y * W + x] = colours[Math.min(5, x * 6 / W)];
            }
        }
        assertEquals(6, ImageMetrics.distinctColours(new Image(W, H, argb), 4));
    }

    @Test
    void distinctColoursIgnoresBinsUnderHalfAPercent() {
        Image img = flat(100, 100, 0xFF808080);
        for (int i = 0; i < 10; i++) {
            img.argb()[i * 37] = 0xFFFF0000;
        }
        assertEquals(1, ImageMetrics.distinctColours(img, 4));
    }

    @Test
    void brightShareOfWhiteIsOne() {
        assertEquals(1.0, ImageMetrics.brightShare(flat(W, H, 0xFFFFFFFF), 0.3f), 1e-9);
        assertEquals(0.5, ImageMetrics.brightShare(leftBlackRightWhite(), 0.3f), 1e-9);
    }

    @Test
    void regionMseOnlyReadsTheRegion() {
        Image a = leftBlackRightWhite();
        Image b = flat(W, H, 0xFF000000);
        assertEquals(0.0, ImageMetrics.regionMse(a, b, 0, 0, W / 2, H), 1e-12);
        assertEquals(1.0, ImageMetrics.regionMse(a, b, W / 2, 0, W / 2, H), 1e-12);
    }

    @Test
    void maskedMseOnlyReadsMaskedPixels() {
        Image a = leftBlackRightWhite();
        Image b = flat(W, H, 0xFF000000);
        boolean[] left = new boolean[W * H];
        boolean[] right = new boolean[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                (x < W / 2 ? left : right)[y * W + x] = true;
            }
        }
        assertEquals(0.0, ImageMetrics.maskedMse(a, b, left), 1e-12);
        assertEquals(1.0, ImageMetrics.maskedMse(a, b, right), 1e-12);
        assertEquals(0.0, ImageMetrics.maskedMse(a, b, new boolean[W * H]));
    }

    // Fixtures

    static Image flat(int w, int h, int argb) {
        int[] px = new int[w * h];
        java.util.Arrays.fill(px, argb);
        return new Image(w, h, px);
    }

    static Image leftBlackRightWhite() {
        int[] px = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                px[y * W + x] = x < W / 2 ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        return new Image(W, H, px);
    }

    /**
     * A blocky test scene: a sky over a ground gradient and opaque rectangles of fixed colours, like block faces
     * seen from a distance, sizes from 0.12 h to 0.4 h (one to three structure cells).
     */
    static Image scene() {
        int[] px = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                px[y * W + x] = y < H * 2 / 5 ? 0xFFB0C8F0 : grey(60 + (y - H * 2 / 5) * 100 / H);
            }
        }
        Random random = new Random(7);
        for (int i = 0; i < 30; i++) {
            int rw = (int) (H * (0.12 + 0.28 * random.nextDouble()));
            int rh = (int) (H * (0.12 + 0.28 * random.nextDouble()));
            int x0 = random.nextInt(W - rw);
            int y0 = random.nextInt(H - rh);
            int colour = 0xFF000000 | random.nextInt(0x1000000);
            for (int y = y0; y < y0 + rh; y++) {
                for (int x = x0; x < x0 + rw; x++) {
                    px[y * W + x] = colour;
                }
            }
        }
        return new Image(W, H, px);
    }

    static Image noise(int w, int h, long seed) {
        Random random = new Random(seed);
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) {
            px[i] = 0xFF000000 | random.nextInt(0x1000000);
        }
        return new Image(w, h, px);
    }

    private static int grey(int v) {
        return 0xFF000000 | v << 16 | v << 8 | v;
    }

    private static Image copy(Image img) {
        return new Image(img.width(), img.height(), img.argb().clone());
    }

    private static Image inverted(Image img) {
        int[] px = new int[img.argb().length];
        for (int i = 0; i < px.length; i++) {
            px[i] = 0xFF000000 | ~img.argb()[i] & 0xFFFFFF;
        }
        return new Image(img.width(), img.height(), px);
    }

    /** The content moved right by {@code dx} pixels, the left edge column repeated. */
    private static Image shiftedBy(Image img, int dx) {
        int w = img.width();
        int h = img.height();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                px[y * w + x] = img.argb()[y * w + Math.max(0, x - dx)];
            }
        }
        return new Image(w, h, px);
    }

    /** The content scaled by {@code s} about the image centre, the edges repeated outside. */
    private static Image scaledAboutCentre(Image img, float s) {
        int w = img.width();
        int h = img.height();
        int[] px = new int[w * h];
        float cx = w / 2f;
        float cy = h / 2f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int sx = Math.clamp((int) Math.floor(cx + (x + 0.5f - cx) / s), 0, w - 1);
                int sy = Math.clamp((int) Math.floor(cy + (y + 0.5f - cy) / s), 0, h - 1);
                px[y * w + x] = img.argb()[sy * w + sx];
            }
        }
        return new Image(w, h, px);
    }
}
