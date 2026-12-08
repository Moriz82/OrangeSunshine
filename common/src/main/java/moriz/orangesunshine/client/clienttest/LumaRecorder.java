package moriz.orangesunshine.client.clienttest;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-frame luminance records of the motion and dose-ramp scenarios (Plan 4 Task 8): the luminance of each pixel of
 * a centre patch, the mean luminance of an {@code n} x {@code n} grid of screen regions, and the summed
 * {@code frameSeconds} of each frame, so a slow frame does not change the measured rate (N10). The counts follow
 * library section 1: a flash is a pair of opposing changes of at least the threshold in a region's mean luminance
 * (WCAG 2.2 general flash), and a pixel crossing is a change of side of a pixel's running mean by more than the
 * threshold. Test code only.
 */
public final class LumaRecorder {
    private final int patchWidth;
    private final int patchHeight;
    private final int regions;
    private final List<float[]> patches = new ArrayList<>();
    private final List<float[]> regionMeans = new ArrayList<>();
    private final List<Float> times = new ArrayList<>();
    private double clock;

    /** A recorder of a {@code patchWidth} x {@code patchHeight} centre patch and a {@code regions} x {@code regions} grid. */
    public LumaRecorder(int patchWidth, int patchHeight, int regions) {
        this.patchWidth = patchWidth;
        this.patchHeight = patchHeight;
        this.regions = regions;
    }

    /** A {@code width} x {@code height} centre patch and the 4 x 4 region grid (a region is a sixteenth of the screen). */
    public static LumaRecorder centre(int width, int height) {
        return new LumaRecorder(width, height, 4);
    }

    /** Records one frame of {@code frameSeconds}. */
    public void record(Image img, float frameSeconds) {
        float[] patch = new float[patchWidth * patchHeight];
        int x0 = (img.width() - patchWidth) / 2;
        int y0 = (img.height() - patchHeight) / 2;
        for (int y = 0; y < patchHeight; y++) {
            for (int x = 0; x < patchWidth; x++) {
                patch[y * patchWidth + x] = (float) ImageMetrics.luminance(img.pixel(x0 + x, y0 + y));
            }
        }
        float[] means = new float[regions * regions];
        ImageMetrics.regionMeans(img, regions, means);
        record(patch, means, frameSeconds);
    }

    /** Records one frame from its patch luminances and region means. */
    public void record(float[] patch, float[] means, float frameSeconds) {
        if (patch.length != patchWidth * patchHeight || means.length != regions * regions) {
            throw new IllegalArgumentException("a frame of " + patch.length + " patch pixels and " + means.length + " regions");
        }
        patches.add(patch);
        regionMeans.add(means);
        clock += frameSeconds;
        times.add((float) clock);
    }

    public int frames() {
        return times.size();
    }

    /** The region means, frame by frame. */
    public float[][] regionSeries() {
        return regionMeans.toArray(new float[0][]);
    }

    /** The summed {@code frameSeconds} at each frame. */
    public float[] times() {
        float[] out = new float[times.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = times.get(i);
        }
        return out;
    }

    /** The most flashes in any 1 s window of any region. */
    public float maxRegionFlashesPerSecond(float threshold) {
        return maxFlashesPerSecond(regionSeries(), times(), threshold);
    }

    /** The most crossings of its running mean by more than {@code threshold} of any patch pixel in any 1 s window. */
    public float maxPixelCrossingsPerSecond(float threshold) {
        float[] t = times();
        int[] at = new int[t.length];
        int max = 0;
        for (int p = 0; p < patchWidth * patchHeight; p++) {
            double sum = 0;
            int side = 0;
            int n = 0;
            for (int f = 0; f < t.length; f++) {
                float v = patches.get(f)[p];
                sum += v;
                double mean = sum / (f + 1);
                int s = v > mean + threshold ? 1 : v < mean - threshold ? -1 : side;
                if (side != 0 && s != side) {
                    at[n++] = f;
                }
                side = s;
            }
            max = Math.max(max, maxInWindow(at, n, t));
        }
        return max;
    }

    /**
     * The most flashes in any 1 s window of any column of {@code series} (frames by regions), with {@code times} the
     * summed seconds of each frame. A change counts once it reaches {@code threshold} from the last extreme in the
     * other direction, and two opposing changes are one flash.
     */
    public static float maxFlashesPerSecond(float[][] series, float[] times, float threshold) {
        if (series.length == 0) {
            return 0f;
        }
        int[] at = new int[series.length];
        int max = 0;
        for (int k = 0; k < series[0].length; k++) {
            int n = 0;
            int dir = 0;
            float lo = series[0][k];
            float hi = lo;
            for (int f = 0; f < series.length; f++) {
                float v = series[f][k];
                if (dir <= 0 && v - lo >= threshold) {
                    at[n++] = f;
                    dir = 1;
                    hi = v;
                } else if (dir >= 0 && hi - v >= threshold) {
                    at[n++] = f;
                    dir = -1;
                    lo = v;
                }
                if (dir >= 0) {
                    hi = Math.max(hi, v);
                }
                if (dir <= 0) {
                    lo = Math.min(lo, v);
                }
            }
            max = Math.max(max, maxInWindow(at, n, times) / 2);
        }
        return max;
    }

    /** {@link #maxFlashesPerSecond} with every frame lasting {@code 1 / fps} s. */
    public static float maxFlashesPerSecond(float[][] series, float threshold, float fps) {
        float[] times = new float[series.length];
        for (int f = 0; f < times.length; f++) {
            times[f] = f / fps;
        }
        return maxFlashesPerSecond(series, times, threshold);
    }

    /** The largest change of any region from frame {@code frame - 1} to {@code frame}, 0 at frame 0. */
    public static float maxStep(float[][] series, int frame) {
        if (frame <= 0 || frame >= series.length) {
            return 0f;
        }
        float max = 0f;
        for (int k = 0; k < series[frame].length; k++) {
            max = Math.max(max, Math.abs(series[frame][k] - series[frame - 1][k]));
        }
        return max;
    }

    /** {@code a - b}, frame by frame and region by region, over the frames both have. */
    public static float[][] minus(float[][] a, float[][] b) {
        int frames = Math.min(a.length, b.length);
        float[][] out = new float[frames][];
        for (int f = 0; f < frames; f++) {
            out[f] = new float[a[f].length];
            for (int k = 0; k < out[f].length; k++) {
                out[f][k] = a[f][k] - b[f][k];
            }
        }
        return out;
    }

    /** The most entries of {@code at[0..n)} (frame indices, ascending) whose times lie in one window of 1 s. */
    private static int maxInWindow(int[] at, int n, float[] times) {
        int max = 0;
        int start = 0;
        for (int end = 0; end < n; end++) {
            while (times[at[end]] - times[at[start]] >= 1f) {
                start++;
            }
            max = Math.max(max, end - start + 1);
        }
        return max;
    }
}
