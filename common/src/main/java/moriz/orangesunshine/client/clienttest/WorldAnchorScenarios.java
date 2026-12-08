package moriz.orangesunshine.client.clienttest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.client.effect.EffectOverrides;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.test.PlaytestResults;

/**
 * The world-anchoring scenarios of the warp modules (Plan 4 Task 8), run in the effect screenshot suite: surface terms
 * move with the world, never with the hand, keep their luminance while the dose ramps, and stay within ruling R23
 * (P4-R7) under camera motion. Each scenario takes the implemented keys of its list, so the Task 9 keys (patterning,
 * colour shifting) join once they land. Test code only.
 */
public final class WorldAnchorScenarios {
    /** The surface terms of the brief, in its order. */
    static final List<EffectKey> SURFACE_KEYS = List.of(Effects.SYMMETRICAL_TEXTURE_REPETITION,
            Effects.ENVIRONMENTAL_PATTERNING, Effects.COLOUR_SHIFTING, Effects.VISUAL_DRIFTING);
    /** The surface terms of the dose ramp: the ones that recolour a surface. */
    static final List<EffectKey> RAMP_KEYS = List.of(Effects.SYMMETRICAL_TEXTURE_REPETITION,
            Effects.ENVIRONMENTAL_PATTERNING, Effects.COLOUR_SHIFTING);
    static final float TURN_DEGREES = 2f;
    /** The vertical FOV of the scene: {@code EffectScene} sets FOV 70, and the player flies (FOV modifier 1.1). */
    static final double FOV_DEGREES = 77;
    static final float HAND_MSE = 1e-3f;
    static final int MIN_HAND_PIXELS = 1000;
    static final int RAMP_FRAMES = 600;
    static final float LUMA_THRESHOLD = 0.1f;
    static final float MAX_PER_SECOND = 3f;
    static final int RECORD_TICKS = 4000;

    private WorldAnchorScenarios() {
    }

    /** Runs the four scenarios as checks of {@code results}. */
    public static void run(PlaytestResults results, ScenarioSupport support) {
        results.run("surfaceEffectsStayOnWorld", () -> surfaceEffectsStayOnWorld(support));
        results.run("handNeverWarped", () -> handNeverWarped(support));
        results.run("patternPhaseStableWhileDoseRamps", () -> patternPhaseStableWhileDoseRamps(support));
        results.run("worldAnchoredWithinR23UnderMotion", () -> worldAnchoredWithinR23UnderMotion(support));
    }

    static List<EffectKey> implemented(List<EffectKey> keys) {
        return keys.stream().filter(EffectExpectations::implemented).toList();
    }

    /** The effect alone moves with the world under a 2 degree turn: a screen-anchored effect fails this. */
    static List<String> surfaceEffectsStayOnWorld(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        for (EffectKey k : implemented(SURFACE_KEYS)) {
            String id = k.id().getPath().replace('/', '_');
            support.setUp(Variant.SURFACES);
            Image a0 = support.shot("anchor_" + id + "_a0");
            support.override(Map.of(k, 1f));
            Image a = support.shot("anchor_" + id + "_a");
            EffectScene.look(support.host(), TURN_DEGREES, 45f);
            // The turn is one fast frame: let the motion guard recover before the shot.
            support.settle();
            Image b = support.shot("anchor_" + id + "_b");
            support.clearOverrides();
            Image b0 = support.shot("anchor_" + id + "_b0");
            Image ra = residual(a, a0);
            Image rb = residual(b, b0);
            int x = ra.width() / 4;
            int y = ra.height() / 4;
            int w = ra.width() / 2;
            int h = ra.height() / 2;
            double moved = ImageMetrics.regionMse(rb, shiftByYaw(ra, TURN_DEGREES, 45f, FOV_DEGREES), x, y, w, h);
            double still = ImageMetrics.regionMse(rb, ra, x, y, w, h);
            OrangeSunshine.LOGGER.info("[playtest] {} residual mse moved with the world {} , stayed on the screen {}", id, moved, still);
            if (!(moved < 0.5 * still)) {
                problems.add(String.format(Locale.ROOT, "%s: the effect did not move with the world (%.3g >= 0.5 * %.3g)", k.id(), moved, still));
            }
        }
        support.setUp(Variant.DAY);
        return problems;
    }

    /** With every surface term at 1, the hand pixels (main depth below 1 at post time) equal the sober hand. */
    static List<String> handNeverWarped(ScenarioSupport support) {
        ScenarioHost host = support.host();
        List<String> problems = new ArrayList<>();
        support.setUp(Variant.SURFACES);
        boolean hidden = host.onClient(client -> client.options.hideGui);
        try {
            host.onClient(client -> {
                client.options.hideGui = false;
                return null;
            });
            support.clearOverrides();
            host.waitFrames(3);
            Image handBaseline = host.windowScreenshot(support.shotPathWithoutExtension("hand_sober"));
            Map<EffectKey, Float> values = new HashMap<>();
            implemented(SURFACE_KEYS).forEach(k -> values.put(k, 1f));
            support.override(values);
            Image img = host.windowScreenshot(support.shotPathWithoutExtension("hand"));
            RenderBackendScenarios.handMaskShare(host);
            boolean[] mask = host.onClient(client -> resample(R2Debug.handMask(), R2Debug.maskWidth(), R2Debug.maskHeight(),
                    img.width(), img.height()));
            int count = 0;
            for (boolean m : mask) {
                count += m ? 1 : 0;
            }
            double mse = ImageMetrics.maskedMse(img, handBaseline, mask);
            OrangeSunshine.LOGGER.info("[playtest] hand pixels {}, masked mse {}", count, mse);
            if (count <= MIN_HAND_PIXELS) {
                problems.add("the hand covers " + count + " pixels, needs more than " + MIN_HAND_PIXELS);
            }
            if (!(mse < HAND_MSE)) {
                problems.add(String.format(Locale.ROOT, "the hand changed under the surface terms: mse %.3g >= %.0e", mse, HAND_MSE));
            }
        } finally {
            host.onClient(client -> {
                client.options.hideGui = hidden;
                return null;
            });
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /** Each recolouring surface term ramps from 0.25 to 1 over 600 frames with time running and must not flash. */
    static List<String> patternPhaseStableWhileDoseRamps(ScenarioSupport support) {
        ScenarioHost host = support.host();
        List<String> problems = new ArrayList<>();
        support.setUp(Variant.SURFACES_FAR);
        host.command("tick unfreeze");
        try {
            for (EffectKey k : implemented(RAMP_KEYS)) {
                support.clearOverrides();
                host.waitFrames(60);
                LumaRecorder rec = LumaRecorder.centre(64, 64);
                float[] seconds = new float[RAMP_FRAMES];
                record(host, new R2Debug.FrameRecorder() {
                    @Override
                    public boolean beforeFrame(int step, float frameSeconds) {
                        if (step >= RAMP_FRAMES) {
                            return false;
                        }
                        seconds[step] = frameSeconds;
                        EffectOverrides.set(k, 0.25f + 0.75f * step / RAMP_FRAMES);
                        return true;
                    }

                    @Override
                    public void onFrame(int step, Image image) {
                        rec.record(image, seconds[step]);
                    }
                });
                support.invalidate();
                float crossings = rec.maxPixelCrossingsPerSecond(LUMA_THRESHOLD);
                float flashes = rec.maxRegionFlashesPerSecond(LUMA_THRESHOLD);
                OrangeSunshine.LOGGER.info("[playtest] {} ramp: {} frames, pixel crossings {} per s, region flashes {} per s",
                        k.id(), rec.frames(), crossings, flashes);
                if (!(crossings <= MAX_PER_SECOND)) {
                    problems.add(k.id() + ": " + crossings + " pixel crossings per second");
                }
                if (!(flashes <= MAX_PER_SECOND)) {
                    problems.add(k.id() + ": " + flashes + " region flashes per second");
                }
            }
        } finally {
            host.onClient(client -> {
                EffectOverrides.clear();
                EffectOverrides.seed(EffectScene.SEED);
                return null;
            });
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /**
     * Ruling P4-R7: under walking, sprinting, sprint-flying across the wrap at x 2040 and a 180 degree per second turn,
     * the surface terms' own contribution to each region's mean luminance (drugged minus sober over the same poses)
     * makes at most 3 flashes per second, and changes by at most 0.1 at the wrap frame.
     */
    static List<String> worldAnchoredWithinR23UnderMotion(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        support.setUp(Variant.SURFACES_FAR);
        Map<EffectKey, Float> values = new HashMap<>();
        implemented(SURFACE_KEYS).forEach(k -> values.put(k, 1f));
        try {
            for (CameraPath path : List.of(CameraPath.straight(4.3f), CameraPath.straight(5.6f), CameraPath.straight(21.6f),
                    CameraPath.yawSweep(Math.PI))) {
                CameraPath.Run drugged = recordPath(support, path, values, null);
                CameraPath.Run sober = recordPath(support, path, Map.of(), drugged);
                float[][] r = LumaRecorder.minus(drugged.regionMeans(), sober.regionMeans());
                float flashes = LumaRecorder.maxFlashesPerSecond(r, drugged.times(), LUMA_THRESHOLD);
                int wrap = CameraPath.wrapFrame(drugged.poses());
                float step = wrap > 0 ? LumaRecorder.maxStep(r, wrap) : 0f;
                OrangeSunshine.LOGGER.info("[playtest] {}: {} frames over {} s, flashes {} per s, wrap frame {} step {}",
                        path.name(), r.length, drugged.times()[drugged.times().length - 1], flashes, wrap, step);
                if (!(flashes <= MAX_PER_SECOND)) {
                    problems.add(path.name() + ": " + flashes + " flashes per second of the effect's contribution");
                }
                if (path.crossesWrap() && wrap <= 0) {
                    problems.add(path.name() + ": the path did not cross the wrap");
                }
                if (path.crossesWrap() && !(step <= LUMA_THRESHOLD)) {
                    problems.add(String.format(Locale.ROOT, "%s: step %.3f at the wrap frame %d", path.name(), step, wrap));
                }
            }
        } finally {
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /** Settles {@code values} at the path start, then records the path (or replays {@code replay}'s poses). */
    private static CameraPath.Run recordPath(ScenarioSupport support, CameraPath path, Map<EffectKey, Float> values, CameraPath.Run replay) {
        ScenarioHost host = support.host();
        support.override(values);
        double[] start = path.start();
        host.onClient(client -> {
            CameraPath.apply(start);
            return null;
        });
        host.waitUntil(() -> host.onClient(client -> client.levelRenderer.hasRenderedAllSections()), 400);
        // The jump to the start is one fast frame: let the motion guard recover before the path starts.
        support.settle();
        CameraPath.Recorder recorder = path.recorder(replay);
        record(host, recorder);
        return recorder.run();
    }

    private static void record(ScenarioHost host, R2Debug.FrameRecorder recorder) {
        host.onClient(client -> {
            R2Debug.startRecording(recorder);
            return null;
        });
        host.waitUntil(() -> host.onClient(client -> R2Debug.recordingDone()), RECORD_TICKS);
    }

    /** The signed per-channel difference {@code a - b}, stored around 128. */
    static Image residual(Image a, Image b) {
        int[] px = new int[a.argb().length];
        for (int i = 0; i < px.length; i++) {
            int p = a.argb()[i];
            int q = b.argb()[i];
            int r = 128 + ((p >> 16 & 0xFF) - (q >> 16 & 0xFF)) / 2;
            int g = 128 + ((p >> 8 & 0xFF) - (q >> 8 & 0xFF)) / 2;
            int bl = 128 + ((p & 0xFF) - (q & 0xFF)) / 2;
            px[i] = 0xFF000000 | r << 16 | g << 8 | bl;
        }
        return new Image(a.width(), a.height(), px);
    }

    /**
     * {@code img} as the world it shows appears after a yaw turn of {@code degrees} to the right, for a camera looking
     * {@code pitch} degrees down with the vertical field of view {@code fovDegrees}. A turn about the world vertical is a
     * rotation of every view ray about the world up axis (in camera space {@code (0, cos pitch, -sin pitch)}), so near
     * the centre the content moves left by about {@code f * tan(degrees) * cos(pitch)} pixels and rolls by
     * {@code degrees * sin(pitch)}. Nearest sampling, edges clamped.
     */
    static Image shiftByYaw(Image img, float degrees, float pitch, double fovDegrees) {
        int w = img.width();
        int h = img.height();
        double f = h / 2.0 / Math.tan(Math.toRadians(fovDegrees / 2));
        double p = Math.toRadians(pitch);
        double kx = 0;
        double ky = Math.cos(p);
        double kz = -Math.sin(p);
        double t = Math.toRadians(degrees);
        double c = Math.cos(t);
        double s = Math.sin(t);
        int[] px = new int[img.argb().length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                // The ray of this pixel after the turn, then the same world point before the turn (Rodrigues).
                double rx = x + 0.5 - w / 2.0;
                double ry = h / 2.0 - (y + 0.5);
                double rz = f;
                double dot = kx * rx + ky * ry + kz * rz;
                double cx = ky * rz - kz * ry;
                double cy = kz * rx - kx * rz;
                double cz = kx * ry - ky * rx;
                double ax = rx * c + cx * s + kx * dot * (1 - c);
                double ay = ry * c + cy * s + ky * dot * (1 - c);
                double az = rz * c + cz * s + kz * dot * (1 - c);
                int sx = (int) Math.floor(w / 2.0 + f * ax / az);
                int sy = (int) Math.floor(h / 2.0 - f * ay / az);
                px[y * w + x] = img.pixel(Math.min(w - 1, Math.max(0, sx)), Math.min(h - 1, Math.max(0, sy)));
            }
        }
        return new Image(w, h, px);
    }

    /** The {@code w} x {@code h} byte mask resampled (nearest) to {@code tw} x {@code th}. */
    static boolean[] resample(byte[] mask, int w, int h, int tw, int th) {
        boolean[] out = new boolean[tw * th];
        if (w <= 0 || h <= 0 || mask.length != w * h) {
            return out;
        }
        for (int y = 0; y < th; y++) {
            int sy = Math.min(h - 1, y * h / th);
            for (int x = 0; x < tw; x++) {
                int sx = Math.min(w - 1, x * w / tw);
                out[y * tw + x] = mask[sy * w + sx] != 0;
            }
        }
        return out;
    }
}
