package moriz.orangesunshine.client.clienttest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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
    /** Review I18: the dose ramp follows the summed frame seconds over 10 s and needs at least 300 frames. */
    static final float RAMP_SECONDS = 10f;
    static final int MIN_RAMP_FRAMES = 300;
    /** Review I19: a camera path recorded below this frame rate is repeated, at most {@link #MAX_PATH_REPEATS} times. */
    static final double MIN_PATH_FPS = 24;
    static final int MAX_PATH_REPEATS = 3;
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

    /**
     * The effect alone moves with the world: a screen-anchored effect fails this. Lattice keys keep the residual check
     * of a 2 degree turn. Drifting compares displacement fields by block matching over a turn of
     * {@value #DRIFT_TURN_DEGREES} degrees, which moves the floor at the centre by more than half of the 0.6-block
     * octave (review I17). Every key also takes a sideways move of {@value #MOVE_BLOCKS} blocks, which catches a pattern
     * without {@code CameraPosFrac} (review M12). {@link AnchorChecks} holds the checks and their negative controls.
     */
    static List<String> surfaceEffectsStayOnWorld(ScenarioSupport support) {
        // The drift phase runs with shader time: pose B must show the same field as pose A.
        support.fixShaderTime(EffectScreenshotScenarios.SHOT_TIME);
        try {
            return surfaceCases(support);
        } finally {
            support.fixShaderTime(Float.NaN);
        }
    }

    private static List<String> surfaceCases(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        for (EffectKey k : implemented(SURFACE_KEYS)) {
            String id = k.id().getPath().replace('/', '_');
            boolean warp = k.equals(Effects.VISUAL_DRIFTING);
            if (!warp) {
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
            } else {
                AnchorChecks.Result turn = anchorCase(support, k, id + "_turn",
                        () -> EffectScene.look(support.host(), DRIFT_TURN_DEGREES, 45f), true);
                report(problems, k, "turn", turn);
            }
            AnchorChecks.Result move = anchorCase(support, k, id + "_move",
                    () -> support.host().command(String.format(Locale.ROOT, "tp @s ~%s ~ ~", MOVE_BLOCKS)), warp);
            report(problems, k, "move", move);
        }
        support.setUp(Variant.DAY);
        return problems;
    }

    /** The turn of the drifting check, and the sideways move of every key, see {@link #surfaceEffectsStayOnWorld}. */
    static final float DRIFT_TURN_DEGREES = 10f;
    static final float MOVE_BLOCKS = 0.7f;
    /** Block-matching radii at 854 x 480: the scene motion of the turn or move, and the drifting displacement. */
    static final int MOTION_RADIUS = 160;
    static final int WARP_RADIUS = 28;

    /** Shoots sober and drugged before and after {@code motion} in SURFACES and runs the warp or recolour check. */
    private static AnchorChecks.Result anchorCase(ScenarioSupport support, EffectKey k, String name, Runnable motion, boolean warp) {
        support.setUp(Variant.SURFACES);
        Image a0 = support.shot("anchor_" + name + "_a0");
        support.override(Map.of(k, 1f));
        Image a = support.shot("anchor_" + name + "_a");
        motion.run();
        // The motion is one fast frame: let the motion guard recover before the shot.
        support.settle();
        Image b = support.shot("anchor_" + name + "_b");
        support.clearOverrides();
        Image b0 = support.shot("anchor_" + name + "_b0");
        return warp ? AnchorChecks.warp(a0, a, b0, b, MOTION_RADIUS, WARP_RADIUS)
                : AnchorChecks.recolour(a0, a, b0, b, MOTION_RADIUS);
    }

    private static void report(List<String> problems, EffectKey k, String what, AnchorChecks.Result r) {
        OrangeSunshine.LOGGER.info("[playtest] {} {}: moved with the world {} , stayed on the screen {} , points {}",
                k.id(), what, r.moved(), r.still(), r.points());
        if (!r.anchored()) {
            problems.add(String.format(Locale.ROOT, "%s %s: not anchored to the world (moved %.3g, still %.3g, %d points)",
                    k.id(), what, r.moved(), r.still(), r.points()));
        }
    }

    /** A hand case: the keys of the shot and the screen terms of its reference (the hand moves only with those). */
    private record HandCase(String name, Map<EffectKey, Float> keys, Map<EffectKey, Float> reference) {
    }

    /** Review I1: hand-colour pixels allowed outside the hand (exact colour coincidences of the world). */
    static final int MAX_STRAY_HAND_PIXELS = 25;
    /** Review I1 positive control: the world outside the hand changes by at least this mse. */
    static final double MIN_WORLD_CHANGE = 1e-4;

    /**
     * Review I1 and I2: no world-anchored term moves or recolours the hand, and none makes a world pixel show the hand.
     * Each case is shot with the hand drawn, against a reference with only its screen terms (lens, twist), which move
     * the whole frame and the hand with it. The hand pixels must equal the reference, no colour that only the hand has
     * may appear beyond 2 pixels outside the hand, and the world outside the hand must change.
     */
    static List<String> handNeverWarped(ScenarioSupport support) {
        ScenarioHost host = support.host();
        List<String> problems = new ArrayList<>();
        support.setUp(Variant.SURFACES);
        boolean hidden = host.onClient(client -> client.options.hideGui);
        support.fixShaderTime(EffectScreenshotScenarios.SHOT_TIME);
        try {
            host.onClient(client -> {
                client.options.hideGui = false;
                return null;
            });
            support.clearOverrides();
            host.waitFrames(3);
            Image sober = host.windowScreenshot(support.shotPathWithoutExtension("hand_sober"));
            RenderBackendScenarios.handMaskShare(host);
            boolean[] mask = host.onClient(client -> resample(R2Debug.handMask(), R2Debug.maskWidth(), R2Debug.maskHeight(),
                    sober.width(), sober.height()));
            int count = 0;
            for (boolean m : mask) {
                count += m ? 1 : 0;
            }
            OrangeSunshine.LOGGER.info("[playtest] hand pixels {}", count);
            if (count <= MIN_HAND_PIXELS) {
                problems.add("the hand covers " + count + " pixels, needs more than " + MIN_HAND_PIXELS);
                return problems;
            }
            Set<Integer> handColours = handOnlyColours(sober, mask);
            Map<EffectKey, Float> surface = new HashMap<>();
            implemented(SURFACE_KEYS).forEach(k -> surface.put(k, 1f));
            List<HandCase> cases = List.of(
                    new HandCase("hand", surface, Map.of()),
                    new HandCase("hand_drifting", Map.of(Effects.VISUAL_DRIFTING, 1f), Map.of()),
                    new HandCase("hand_object_alteration", Map.of(Effects.OBJECT_ALTERATION, 1f), Map.of()),
                    // Perspective also writes the lens. Field of view at 1 gives the same lens (max combine), so the
                    // reference holds the lens alone.
                    new HandCase("hand_perspective", Map.of(Effects.PERSPECTIVE_DISTORTIONS, 0.5f, Effects.FIELD_OF_VIEW_ALTERATION, 1f),
                            Map.of(Effects.FIELD_OF_VIEW_ALTERATION, 1f)),
                    new HandCase("hand_drifting_lens_twisting", Map.of(Effects.VISUAL_DRIFTING, 1f,
                            Effects.FIELD_OF_VIEW_ALTERATION, 1f, Effects.VISUAL_TWISTING, 1f),
                            Map.of(Effects.FIELD_OF_VIEW_ALTERATION, 1f, Effects.VISUAL_TWISTING, 1f)));
            for (HandCase c : cases) {
                if (!c.keys().keySet().stream().allMatch(EffectExpectations::implemented)) {
                    continue;
                }
                boolean[] hand = mask;
                Image reference = sober;
                if (!c.reference().isEmpty()) {
                    support.override(c.reference());
                    reference = host.windowScreenshot(support.shotPathWithoutExtension(c.name() + "_reference"));
                    hand = colourMask(reference, handColours);
                }
                support.override(c.keys());
                Image img = host.windowScreenshot(support.shotPathWithoutExtension(c.name()));
                boolean[] near = dilate(hand, reference.width(), reference.height(), 2);
                double mse = ImageMetrics.maskedMse(img, reference, hand);
                int stray = 0;
                boolean[] world = new boolean[near.length];
                for (int i = 0; i < near.length; i++) {
                    world[i] = !near[i];
                    if (!near[i] && handColours.contains(img.argb()[i] & 0xFFFFFF)) {
                        stray++;
                    }
                }
                double changed = ImageMetrics.maskedMse(img, reference, world);
                OrangeSunshine.LOGGER.info("[playtest] {}: hand mse {}, hand colours outside the hand {}, world change {}",
                        c.name(), mse, stray, changed);
                if (!(mse < HAND_MSE)) {
                    problems.add(String.format(Locale.ROOT, "%s: the hand changed: mse %.3g >= %.0e", c.name(), mse, HAND_MSE));
                }
                if (stray > MAX_STRAY_HAND_PIXELS) {
                    problems.add(String.format(Locale.ROOT, "%s: %d world pixels show the hand", c.name(), stray));
                }
                if (!(changed >= MIN_WORLD_CHANGE)) {
                    problems.add(String.format(Locale.ROOT, "%s: the world outside the hand did not change: mse %.3g", c.name(), changed));
                }
            }
        } finally {
            host.onClient(client -> {
                client.options.hideGui = hidden;
                return null;
            });
            support.fixShaderTime(Float.NaN);
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /** The exact colours (rgb) of hand pixels that no pixel outside the hand has in {@code img}. */
    static Set<Integer> handOnlyColours(Image img, boolean[] hand) {
        Set<Integer> inside = new HashSet<>();
        Set<Integer> outside = new HashSet<>();
        for (int i = 0; i < hand.length; i++) {
            (hand[i] ? inside : outside).add(img.argb()[i] & 0xFFFFFF);
        }
        inside.removeAll(outside);
        return inside;
    }

    static boolean[] colourMask(Image img, Set<Integer> colours) {
        boolean[] out = new boolean[img.argb().length];
        for (int i = 0; i < out.length; i++) {
            out[i] = colours.contains(img.argb()[i] & 0xFFFFFF);
        }
        return out;
    }

    static boolean[] dilate(boolean[] mask, int w, int h, int r) {
        boolean[] out = new boolean[mask.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!mask[y * w + x]) {
                    continue;
                }
                for (int dy = Math.max(0, y - r); dy <= Math.min(h - 1, y + r); dy++) {
                    for (int dx = Math.max(0, x - r); dx <= Math.min(w - 1, x + r); dx++) {
                        out[dy * w + dx] = true;
                    }
                }
            }
        }
        return out;
    }

    /**
     * Each recolouring surface term ramps from 0.25 to 1 over 10 s of summed frame seconds with time running and must
     * not flash. A slow client keeps the same sweep rate, and a run with fewer than 300 frames fails (review I18).
     */
    static List<String> patternPhaseStableWhileDoseRamps(ScenarioSupport support) {
        ScenarioHost host = support.host();
        List<String> problems = new ArrayList<>();
        support.setUp(Variant.SURFACES_FAR);
        problems.addAll(litFloor(support, "ramp_start"));
        host.command("tick unfreeze");
        try {
            for (EffectKey k : implemented(RAMP_KEYS)) {
                support.clearOverrides();
                host.waitFrames(60);
                LumaRecorder rec = LumaRecorder.centre(64, 64);
                List<Float> seconds = new ArrayList<>();
                double[] elapsed = new double[1];
                record(host, new R2Debug.FrameRecorder() {
                    @Override
                    public boolean beforeFrame(int step, float frameSeconds) {
                        if (step > 0) {
                            elapsed[0] += frameSeconds;
                        }
                        if (elapsed[0] > RAMP_SECONDS) {
                            return false;
                        }
                        seconds.add(frameSeconds);
                        EffectOverrides.set(k, 0.25f + 0.75f * (float) (elapsed[0] / RAMP_SECONDS));
                        return true;
                    }

                    @Override
                    public void onFrame(int step, Image image) {
                        rec.record(image, seconds.get(step));
                    }
                });
                support.invalidate();
                float crossings = rec.maxPixelCrossingsPerSecond(LUMA_THRESHOLD);
                float flashes = rec.maxRegionFlashesPerSecond(LUMA_THRESHOLD);
                OrangeSunshine.LOGGER.info("[playtest] {} ramp: {} frames over {} s, pixel crossings {} per s, region flashes {} per s",
                        k.id(), rec.frames(), elapsed[0], crossings, flashes);
                if (rec.frames() < MIN_RAMP_FRAMES) {
                    problems.add(String.format(Locale.ROOT, "%s: the ramp drew %d frames over %.2f s, needs %d",
                            k.id(), rec.frames(), elapsed[0], MIN_RAMP_FRAMES));
                }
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
        problems.addAll(litFloor(support, "motion_start"));
        Map<EffectKey, Float> values = new HashMap<>();
        implemented(SURFACE_KEYS).forEach(k -> values.put(k, 1f));
        try {
            for (CameraPath path : List.of(CameraPath.straight(4.3f), CameraPath.straight(5.6f), CameraPath.straight(21.6f),
                    CameraPath.yawSweep(Math.PI))) {
                CameraPath.Run drugged = null;
                double fps = 0;
                for (int attempt = 0; attempt <= MAX_PATH_REPEATS; attempt++) {
                    drugged = recordPath(support, path, values, null);
                    fps = frameRate(drugged);
                    OrangeSunshine.LOGGER.info("[playtest] {} attempt {}: {} frames, {} fps", path.name(), attempt + 1,
                            drugged.times().length, fps);
                    if (fps >= MIN_PATH_FPS) {
                        break;
                    }
                }
                if (!(fps >= MIN_PATH_FPS)) {
                    problems.add(String.format(Locale.ROOT, "%s: recorded at %.1f fps after %d repeats, needs %.0f",
                            path.name(), fps, MAX_PATH_REPEATS, MIN_PATH_FPS));
                    continue;
                }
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

    /** Review I19: the frames per second of a recorded path. */
    static double frameRate(CameraPath.Run run) {
        float[] t = run.times();
        return t.length < 2 || t[t.length - 1] <= 0f ? 0 : (t.length - 1) / (double) t[t.length - 1];
    }

    /** Review M11: shoots {@code name} and checks that the floor at the centre is lit. */
    private static List<String> litFloor(ScenarioSupport support, String name) {
        double centre = ImageMetrics.centreLuminance(support.shot(name), EffectScreenshotScenarios.CENTRE_PATCH);
        OrangeSunshine.LOGGER.info("[playtest] {} centre patch luminance {}", name, centre);
        return centre >= EffectScreenshotScenarios.MIN_CENTRE_LUMINANCE ? List.of()
                : List.of(String.format(Locale.ROOT, "%s: the floor at the centre is unlit, luminance %.4f", name, centre));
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
