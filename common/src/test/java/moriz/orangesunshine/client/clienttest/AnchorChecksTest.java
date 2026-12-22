package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * Ruling P4-R15 (6): each world-anchoring check is proven on synthetic images. The scene is a random texture that the
 * camera move shifts by {@link #MOVE} pixels. A world-anchored term passes. A screen-anchored term and a term that
 * reads the camera-relative position without {@code CameraPosFrac} (which a camera move carries along like a screen
 * term) must fail.
 */
class AnchorChecksTest {
    private static final int W = 320;
    private static final int H = 200;
    /** The scene motion between the poses in pixels: about half of the field period below. */
    private static final double[] MOVE = {31, 9};
    private static final double WARP = 6;
    private static final double PERIOD = 70;

    private final float[][] texture = texture(W + 200, H + 200, 7);

    /** How a term places its pattern: by world position, by screen position, or by camera-relative position. */
    private enum Anchor {
        WORLD,
        SCREEN,
        CAMERA_RELATIVE
    }

    @Test
    void worldAnchoredWarpPasses() {
        AnchorChecks.Result r = warpCase(Anchor.WORLD);
        assertTrue(r.anchored(), r.toString());
    }

    @Test
    void screenAnchoredWarpFails() {
        AnchorChecks.Result r = warpCase(Anchor.SCREEN);
        assertFalse(r.anchored(), r.toString());
        assertTrue(r.points() >= AnchorChecks.MIN_POINTS, "the control must fail on its errors, not on missing points: " + r);
    }

    @Test
    void warpWithoutCameraPosFracFailsTheMove() {
        AnchorChecks.Result r = warpCase(Anchor.CAMERA_RELATIVE);
        assertFalse(r.anchored(), r.toString());
        assertTrue(r.points() >= AnchorChecks.MIN_POINTS, r.toString());
    }

    @Test
    void worldAnchoredRecolourPasses() {
        AnchorChecks.Result r = recolourCase(Anchor.WORLD);
        assertTrue(r.anchored(), r.toString());
    }

    @Test
    void screenAnchoredRecolourFails() {
        AnchorChecks.Result r = recolourCase(Anchor.SCREEN);
        assertFalse(r.anchored(), r.toString());
        assertTrue(r.points() >= AnchorChecks.MIN_POINTS, r.toString());
    }

    @Test
    void recolourWithoutCameraPosFracFailsTheMove() {
        AnchorChecks.Result r = recolourCase(Anchor.CAMERA_RELATIVE);
        assertFalse(r.anchored(), r.toString());
        assertTrue(r.points() >= AnchorChecks.MIN_POINTS, r.toString());
    }

    @Test
    void matchStaysInsideAShotSizedFrame() {
        // 854 x 480 puts a grid row whose block would end at y = 480 (found in the NeoForge run).
        int w = 854;
        int h = 480;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) {
            int v = (int) (texture[(i / w) % texture.length][(i % w) % texture[0].length] * 255);
            px[i] = 0xFF000000 | v << 16 | v << 8 | v;
        }
        Image img = new Image(w, h, px);
        AnchorChecks.Field f = AnchorChecks.match(img, img, 8);
        assertTrue(f.y(f.rows() - 1) + AnchorChecks.HALF < h, "last row " + f.y(f.rows() - 1));
        assertTrue(f.x(f.cols() - 1) + AnchorChecks.HALF < w, "last col " + f.x(f.cols() - 1));
    }

    @Test
    void matchFindsAKnownShift() {
        Image base = render((x, y) -> sample(x, y));
        Image moved = render((x, y) -> sample(x + 13, y - 4));
        AnchorChecks.Field f = AnchorChecks.match(moved, base, 24);
        int ok = 0;
        int right = 0;
        for (int i = 0; i < f.valid().length; i++) {
            if (f.valid()[i]) {
                ok++;
                right += f.dx()[i] == 13 && f.dy()[i] == -4 ? 1 : 0;
            }
        }
        assertTrue(ok > 100 && right >= 0.95 * ok, right + " of " + ok);
    }

    /** a0 and a at pose A (camera offset 0), b and b0 at pose B (camera offset MOVE). */
    private AnchorChecks.Result warpCase(Anchor anchor) {
        Image a0 = render((x, y) -> sample(x, y));
        Image a = render((x, y) -> sample(x + fx(x, y), y + fy(x, y)));
        Image b0 = render((x, y) -> sample(x + MOVE[0], y + MOVE[1]));
        Image b = render((x, y) -> {
            // The world point of this pixel at pose B, and where the term evaluates its field.
            double wx = x + MOVE[0];
            double wy = y + MOVE[1];
            double px = anchor == Anchor.WORLD ? wx : x;
            double py = anchor == Anchor.WORLD ? wy : y;
            return sample(wx + fx(px, py), wy + fy(px, py));
        });
        return AnchorChecks.warp(a0, a, b0, b, 48, 12);
    }

    private AnchorChecks.Result recolourCase(Anchor anchor) {
        Image a0 = render((x, y) -> sample(x, y));
        Image a = render((x, y) -> sample(x, y) + tint(x, y));
        Image b0 = render((x, y) -> sample(x + MOVE[0], y + MOVE[1]));
        Image b = render((x, y) -> {
            double px = anchor == Anchor.WORLD ? x + MOVE[0] : x;
            double py = anchor == Anchor.WORLD ? y + MOVE[1] : y;
            return sample(x + MOVE[0], y + MOVE[1]) + tint(px, py);
        });
        return AnchorChecks.recolour(a0, a, b0, b, 48);
    }

    private static double fx(double x, double y) {
        return WARP * Math.sin(2 * Math.PI * x / PERIOD + 0.7 * Math.sin(2 * Math.PI * y / (1.3 * PERIOD)));
    }

    private static double fy(double x, double y) {
        return WARP * Math.cos(2 * Math.PI * y / PERIOD + 0.9 * Math.sin(2 * Math.PI * x / (1.7 * PERIOD)));
    }

    /** A mirrored stripe lattice of period 40 pixels, like a recolouring term. */
    private static double tint(double x, double y) {
        double u = Math.abs(((x + y * 0.3) % 40 + 40) % 40 - 20) / 20.0;
        return 0.15 * (u - 0.5);
    }

    private interface Shade {
        double at(double x, double y);
    }

    private static Image render(Shade shade) {
        int[] px = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int v = (int) Math.round(Math.max(0, Math.min(1, shade.at(x, y))) * 255);
                px[y * W + x] = 0xFF000000 | v << 16 | v << 8 | v;
            }
        }
        return new Image(W, H, px);
    }

    /** The texture at a fractional scene position, bilinear, offset so that moves stay inside it. */
    private double sample(double x, double y) {
        double sx = x + 100;
        double sy = y + 100;
        int x0 = (int) Math.floor(sx);
        int y0 = (int) Math.floor(sy);
        double fx = sx - x0;
        double fy = sy - y0;
        double top = texture[y0][x0] * (1 - fx) + texture[y0][x0 + 1] * fx;
        double bottom = texture[y0 + 1][x0] * (1 - fx) + texture[y0 + 1][x0 + 1] * fx;
        return top * (1 - fy) + bottom * fy;
    }

    /** Two octaves of smooth value noise (periods 6 and 23 pixels), 0.2 to 0.8. */
    private static float[][] texture(int w, int h, long seed) {
        Random random = new Random(seed);
        float[][] t = new float[h][w];
        for (int period : new int[] {6, 23}) {
            int gw = w / period + 2;
            int gh = h / period + 2;
            float[][] g = new float[gh][gw];
            for (float[] row : g) {
                for (int i = 0; i < gw; i++) {
                    row[i] = random.nextFloat();
                }
            }
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double gx = (double) x / period;
                    double gy = (double) y / period;
                    int ix = (int) gx;
                    int iy = (int) gy;
                    double u = smooth(gx - ix);
                    double v = smooth(gy - iy);
                    double top = g[iy][ix] * (1 - u) + g[iy][ix + 1] * u;
                    double bottom = g[iy + 1][ix] * (1 - u) + g[iy + 1][ix + 1] * u;
                    t[y][x] += (float) ((top * (1 - v) + bottom * v) * 0.3);
                }
            }
        }
        for (float[] row : t) {
            for (int i = 0; i < row.length; i++) {
                row[i] += 0.2f;
            }
        }
        return t;
    }

    private static double smooth(double f) {
        return f * f * (3 - 2 * f);
    }
}
