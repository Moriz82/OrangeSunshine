package moriz.orangesunshine.client.clienttest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.PSClientConfig;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.client.effect.ClientEffects;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.test.PlaytestResults;
import net.minecraft.client.CameraType;

/**
 * The shots of the Task 8 fix round 1 (ruling P4-R15): object activation on a free-standing block (review I9), heat
 * with and without a depth term (I12), double vision with vibration and symmetry (I13) and drifting under water (I15).
 * Each keeps its shots for the visual review and checks what it can measure. Test code only.
 */
public final class WarpShotScenarios {
    /** Review I9: the block outline grows at the swell and shrinks at the shrink by at least this share of its area. */
    static final double BREATHE_AREA_CHANGE = 0.05;
    /** Review I12: heat with a depth term may differ from heat alone by at most this share of the heat's own change. */
    static final double HEAT_STEP_SHARE = 0.1;
    /** Review I13: every floor region shows the doubling, at least this share of the median region. */
    static final double DOUBLE_REGION_SHARE = 0.2;
    /**
     * Review I15: the water terms change a drifting frame under water by at least this share of the change drifting
     * alone makes there. Relative, because the dim blue underwater scene has little contrast.
     */
    static final double WATER_VISIBLE_SHARE = 0.25;
    /**
     * Ruling P4-R21: the rows of the far outline pose as shares of the frame height. The red and the yellow wool pillar
     * stand in front of the sky there, and no floor tile or other block of their colours reaches these rows.
     */
    static final double OUTLINE_TOP = 0.25;
    static final double OUTLINE_BOTTOM = 0.41;

    /** One outline shot: {@code key} at {@code intensity} and shader time {@code time}. */
    private record OutlineShot(EffectKey key, float intensity, float time) {
    }

    private static final List<OutlineShot> OUTLINE_SHOTS = List.of(
            new OutlineShot(Effects.VISUAL_DRIFTING, 0.5f, 1f),
            new OutlineShot(Effects.VISUAL_DRIFTING, 1f, 1f),
            new OutlineShot(Effects.OBJECT_ALTERATION, 0.5f, 1f),
            new OutlineShot(Effects.OBJECT_ALTERATION, 1f, 1f),
            new OutlineShot(Effects.PERSPECTIVE_DISTORTIONS, 0.5f, 1f),
            new OutlineShot(Effects.PERSPECTIVE_DISTORTIONS, 1f, 1f),
            // The parallax swings with sin(2 pi t / 16): its peaks are at 4 s and 12 s.
            new OutlineShot(Effects.DEPTH_PERCEPTION_DISTORTIONS, 0.5f, 4f),
            new OutlineShot(Effects.DEPTH_PERCEPTION_DISTORTIONS, 1f, 4f),
            new OutlineShot(Effects.DEPTH_PERCEPTION_DISTORTIONS, 1f, 12f));

    private WarpShotScenarios() {
    }

    public static void run(PlaytestResults results, ScenarioSupport support) {
        results.run("objectActivationSwellsAndShrinks", () -> objectActivation(support));
        results.run("objectActivationMeasuresFromTheCamera", () -> crosshairFromCamera(support));
        results.run("heatKeepsItsStrengthWithDepth", () -> heatWithDepth(support));
        results.run("doubleVisionStaysOnEveryTile", () -> doubleWithSymmetry(support));
        results.run("driftingUnderWater", () -> underWater(support));
        results.run("outlinesStayWhole", () -> outlines(support));
    }

    /**
     * Review I9: a gold block in the air 4 blocks ahead at eye height with the sky behind it. At shader time 1 s the
     * breathing swells (sin = 1), at 3 s it shrinks (sin = -1), at 2 s it rests.
     */
    static List<String> objectActivation(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        ScenarioHost host = support.host();
        support.setUp(Variant.DAY);
        try {
            host.command("setblock 0 6 4 minecraft:gold_block");
            EffectScene.look(host, 0f, 0f);
            host.waitUntil(() -> host.onClient(client -> client.levelRenderer.hasRenderedAllSections()), 200);
            double[] area = new double[3];
            float[] times = {2f, 1f, 3f};
            String[] names = {"rest", "swell", "shrink"};
            for (int i = 0; i < 3; i++) {
                support.fixShaderTime(times[i]);
                Image img = support.shot(Effects.OBJECT_ACTIVATION, 1f, "object_activation_block_" + names[i]);
                area[i] = goldPixels(img);
            }
            OrangeSunshine.LOGGER.info("[playtest] object activation gold pixels rest {}, swell {}, shrink {}", area[0], area[1], area[2]);
            if (area[0] < 500) {
                problems.add("the gold block covers only " + area[0] + " pixels at rest");
            }
            if (!(area[1] >= area[0] * (1 + BREATHE_AREA_CHANGE))) {
                problems.add(String.format(Locale.ROOT, "the block did not swell past its outline: %.0f -> %.0f px", area[0], area[1]));
            }
            if (!(area[2] <= area[0] * (1 - BREATHE_AREA_CHANGE))) {
                problems.add(String.format(Locale.ROOT, "the block did not shrink: %.0f -> %.0f px", area[0], area[2]));
            }
        } finally {
            support.fixShaderTime(Float.NaN);
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /**
     * Ruling P4-R21 (N4): in every camera view the breathing distance is the view depth of the block under the
     * crosshair. Stone walls stand south and north of the player, and the camera looks along z.
     */
    static List<String> crosshairFromCamera(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        ScenarioHost host = support.host();
        support.setUp(Variant.DAY);
        try {
            host.command("fill -3 5 6 3 9 6 minecraft:stone");
            host.command("fill -3 5 -4 3 9 -4 minecraft:stone");
            EffectScene.look(host, 0f, 0f);
            support.override(Map.of(Effects.OBJECT_ACTIVATION, 1f));
            for (CameraType type : CameraType.values()) {
                host.onClient(client -> {
                    client.options.setCameraType(type);
                    return null;
                });
                host.waitTicks(3);
                double[] measured = host.onClient(client -> {
                    var camera = client.gameRenderer.getMainCamera();
                    double wall = camera.forwardVector().z() > 0 ? 6 - camera.position().z : camera.position().z + 3;
                    return new double[] {ClientEffects.frame().crosshairDistance(), wall, camera.position().z};
                });
                OrangeSunshine.LOGGER.info("[playtest] {} crosshair distance {}, wall depth {}, camera z {}", type,
                        measured[0], measured[1], measured[2]);
                if (!(Math.abs(measured[0] - measured[1]) <= 0.05)) {
                    problems.add(String.format(Locale.ROOT, "%s: the crosshair distance is %.2f, the wall is %.2f blocks from the camera",
                            type, measured[0], measured[1]));
                }
            }
        } finally {
            host.onClient(client -> {
                client.options.setCameraType(CameraType.FIRST_PERSON);
                return null;
            });
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /** Gold block pixels: saturated yellow. */
    static int goldPixels(Image img) {
        int n = 0;
        for (int p : img.argb()) {
            int r = p >> 16 & 0xFF;
            int g = p >> 8 & 0xFF;
            int b = p & 0xFF;
            if (r > 150 && g > 110 && b < 0.55 * r && g < 1.05 * r && r - b > 90) {
                n++;
            }
        }
        return n;
    }

    /**
     * Review I12: heat alone (no depth pass) against heat with depth perception at shader time 8 s, where its parallax
     * is 0 but it still turns the depth pass on. The shimmer must stay the same.
     */
    static List<String> heatWithDepth(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        support.setUp(Variant.DAY);
        support.fixShaderTime(8f);
        try {
            Image sober = support.shot("heat_sober");
            support.override(Map.of(Effects.INCREASED_BODILY_TEMPERATURE, 1f));
            Image heat = support.shot("heat_alone");
            support.override(Map.of(Effects.INCREASED_BODILY_TEMPERATURE, 1f, Effects.DEPTH_PERCEPTION_DISTORTIONS, 1f));
            Image both = support.shot("heat_with_depth");
            double own = ImageMetrics.mse(heat, sober);
            double step = ImageMetrics.mse(both, heat);
            OrangeSunshine.LOGGER.info("[playtest] heat change {}, heat with depth against heat alone {}", own, step);
            if (!(step <= HEAT_STEP_SHARE * own)) {
                problems.add(String.format(Locale.ROOT, "heat changes with the depth pass: mse %.3g > %.2f * %.3g", step, HEAT_STEP_SHARE, own));
            }
        } finally {
            support.fixShaderTime(Float.NaN);
            support.clearOverrides();
        }
        return problems;
    }

    /**
     * Review I13: in SURFACES, double vision with vibration and symmetry against vibration and symmetry alone. The
     * doubling must show in every region of the floor, mirrored tiles included.
     */
    static List<String> doubleWithSymmetry(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        support.setUp(Variant.SURFACES);
        support.fixShaderTime(EffectScreenshotScenarios.SHOT_TIME);
        try {
            support.override(Map.of(Effects.VIBRATING_VISION, 1f, Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f));
            Image without = support.shot("double_combo_without_double");
            support.override(Map.of(Effects.DOUBLE_VISION, 1f, Effects.VIBRATING_VISION, 1f, Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f));
            Image with = support.shot("double_combo");
            int n = 4;
            double[] regions = new double[n * n];
            int w = with.width() / n;
            int h = with.height() / n;
            for (int r = 0; r < n; r++) {
                for (int c = 0; c < n; c++) {
                    regions[r * n + c] = ImageMetrics.regionMse(with, without, c * w, r * h, w, h);
                }
            }
            // The top row may hold the horizon: the floor is the lower three rows.
            double[] floor = Arrays.copyOfRange(regions, n, n * n);
            double[] sorted = floor.clone();
            Arrays.sort(sorted);
            double median = sorted[sorted.length / 2];
            OrangeSunshine.LOGGER.info("[playtest] double vision over symmetry by region {}", Arrays.toString(regions));
            if (!(sorted[0] >= DOUBLE_REGION_SHARE * median)) {
                problems.add(String.format(Locale.ROOT, "a floor region lost the doubling: min %.3g < %.2f * median %.3g",
                        sorted[0], DOUBLE_REGION_SHARE, median));
            }
        } finally {
            support.fixShaderTime(Float.NaN);
            support.clearOverrides();
        }
        return problems;
    }

    /**
     * Review I15: drifting at 1 with the camera under water, with the water terms (two-phase flow and wobble) on and
     * with {@code doWaterDistortion} off. The water terms must show and follow the setting.
     */
    static List<String> underWater(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        ScenarioHost host = support.host();
        support.setUp(Variant.DAY);
        PSClientConfig.Visual visual = PSClientConfig.getConfig().visual;
        boolean water = visual.doWaterDistortion;
        support.fixShaderTime(EffectScreenshotScenarios.SHOT_TIME);
        try {
            host.command("fill -2 5 -2 3 9 3 minecraft:water");
            host.waitUntil(() -> host.onClient(client -> client.player.isUnderWater()), 200);
            host.waitUntil(() -> host.onClient(client -> client.levelRenderer.hasRenderedAllSections()), 200);
            support.clearOverrides();
            Image sober = support.shot("underwater_sober");
            EffectKey k = Effects.VISUAL_DRIFTING;
            Image on = support.shot(k, 1f, "underwater_visual_drifting_1");
            host.onClient(client -> {
                visual.doWaterDistortion = false;
                return null;
            });
            support.invalidate();
            support.override(Map.of(k, 1f));
            Image off = support.shot("underwater_visual_drifting_1_water_off");
            double mse = ImageMetrics.mse(on, off);
            double drift = ImageMetrics.mse(off, sober);
            OrangeSunshine.LOGGER.info("[playtest] under water, drifting with the water terms against without: mse {}, drifting alone {}",
                    mse, drift);
            if (!(mse >= WATER_VISIBLE_SHARE * drift) || !(drift > 0)) {
                problems.add(String.format(Locale.ROOT, "the water terms do not show under water: mse %.3g < %.2f * %.3g",
                        mse, WATER_VISIBLE_SHARE, drift));
            }
        } finally {
            host.onClient(client -> {
                visual.doWaterDistortion = water;
                return null;
            });
            support.fixShaderTime(Float.NaN);
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /**
     * Ruling P4-R21 (I3, I6): a red and a yellow wool pillar stay one piece under every displacement term, in two
     * poses. In {@code DAY} they are the far pillars of the structure, without the glass and the leaves in front of
     * them, so nothing covers them. In the near pose they stand 5 blocks away on plain grass, where a near object
     * grows and slides most, and every row of the frame counts.
     */
    static List<String> outlines(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        ScenarioHost host = support.host();
        support.setUp(Variant.DAY);
        try {
            host.command("fill -3 5 12 3 6 12 minecraft:air");
            outlinePose(support, "far", OUTLINE_TOP, OUTLINE_BOTTOM, problems);
            host.command("fill -12 5 -4 12 12 24 minecraft:air");
            host.command("fill -12 4 -4 12 4 24 minecraft:grass_block");
            host.command("fill 2 5 5 2 7 5 minecraft:yellow_wool");
            host.command("fill -2 5 5 -2 7 5 minecraft:red_wool");
            outlinePose(support, "near", 0, 1, problems);
        } finally {
            support.fixShaderTime(Float.NaN);
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    private static void outlinePose(ScenarioSupport support, String pose, double from, double to, List<String> problems) {
        ScenarioHost host = support.host();
        host.waitTicks(5);
        host.waitUntil(() -> host.onClient(client -> client.levelRenderer.hasRenderedAllSections()), 200);
        support.clearOverrides();
        Image sober = support.shot("outline_" + pose + "_sober");
        int top = (int) Math.round(from * sober.height());
        int bottom = (int) Math.round(to * sober.height());
        for (OutlineShot o : OUTLINE_SHOTS) {
            support.fixShaderTime(o.time());
            String name = String.format(Locale.ROOT, "outline_%s_%s_%s_t%s", pose, o.key().id().getPath().replace("visual/", ""),
                    ScenarioSupport.format(o.intensity()), ScenarioSupport.format(o.time()));
            Image shot = support.shot(o.key(), o.intensity(), name);
            OutlineChecks.Rows red = OutlineChecks.compare(sober, shot, OutlineChecks.RED_WOOL, top, bottom);
            OutlineChecks.Rows yellow = OutlineChecks.compare(sober, shot, OutlineChecks.YELLOW_WOOL, top, bottom);
            OrangeSunshine.LOGGER.info("[playtest] {} red pillar {}, yellow pillar {}", name, red, yellow);
            if (!red.whole()) {
                problems.add(name + ": the red pillar is torn: " + red);
            }
            if (!yellow.whole()) {
                problems.add(name + ": the yellow pillar is torn: " + yellow);
            }
        }
    }
}
