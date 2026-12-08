package moriz.orangesunshine.client.clienttest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import moriz.orangesunshine.client.clienttest.EffectExpectations.Kind;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.client.clienttest.ReferenceFrames.Entry;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.test.PlaytestResults;

/**
 * The effect screenshot suite of both loaders (Plan 4 Task 6). Shots go to
 * {@code <outputDir>/effects/<loader>/<id>_<intensity>.png} and the results to
 * {@code <outputDir>/effects-<loader>/results.json} ({@link PlaytestResults}, Plan 1b format). It checks the sober
 * {@code DAY} baseline, every {@link EffectExpectations#implemented} {@link Kind#SCREEN} key at 0, 0.25, 0.5, 1 and
 * its level midpoints (zero equals the baseline, deterministic, visible at full, monotonic), every implemented
 * {@link Kind#SCREEN_TEMPORAL} key under a scripted camera turn, the structure calibration and the reference sheets.
 * A failed check fails alone. Any other exception stops the suite as the failed check {@code run_completes}.
 */
public final class EffectScreenshotScenarios {
    static final double ZERO_EQUALS_BASELINE = 1e-4;
    static final double DETERMINISTIC = 1e-5;
    static final double VISIBLE_AT_FULL = 2e-3;
    static final double MONOTONIC_SLACK = 1e-4;
    /** The {@code SCREEN_TEMPORAL} camera turn: 2 degrees per frame for 10 frames. */
    static final float TURN_DEGREES_PER_FRAME = 2f;
    static final int TURN_FRAMES = 10;
    /** A shot at or below this mean luminance is black (as {@code ScreenshotChecks.MIN_LUMINANCE}). */
    static final double MIN_LUMINANCE = 0.05;

    private EffectScreenshotScenarios() {
    }

    /** Runs the suite and writes its {@code results.json}. Returns the finished results. */
    public static PlaytestResults run(ScenarioHost host) {
        PlaytestResults results = new PlaytestResults("effects-" + host.loader(), Map.of());
        String dir = "effects/" + host.loader();
        try {
            ScenarioSupport support = new ScenarioSupport(host, dir);
            support.setUp(Variant.DAY);
            Image baseline = support.baseline();
            Path baselineFile = host.outputDir().resolve(support.shotPath("baseline_day"));
            results.run("baselineWritten", () -> {
                List<String> problems = new ArrayList<>();
                if (!Files.isRegularFile(baselineFile)) {
                    problems.add("no baseline " + baselineFile);
                }
                double luminance = ImageMetrics.meanLuminance(baseline);
                if (luminance <= MIN_LUMINANCE) {
                    problems.add(String.format(Locale.ROOT, "baseline is black: mean luminance %.4f", luminance));
                }
                return problems;
            });
            results.run("baselineDeterministic", () -> {
                double mse = ImageMetrics.mse(baseline, support.baseline());
                return mse < DETERMINISTIC ? List.of() : List.of(String.format(Locale.ROOT, "two sober baselines differ: mse %.3g >= %.0e", mse, DETERMINISTIC));
            });
            results.run("variantBaselines", () -> variantBaselines(support));
            support.setUp(Variant.DAY);
            // A fresh baseline of the rebuilt scene (Task 6 review minor 2): the keys compare against this scene.
            Image dayBaseline = support.baseline();
            for (EffectKey key : Effects.all()) {
                if (!EffectExpectations.implemented(key)) {
                    continue;
                }
                if (EffectExpectations.kind(key) == Kind.SCREEN) {
                    screenChecks(results, support, dayBaseline, key);
                } else if (EffectExpectations.kind(key) == Kind.SCREEN_TEMPORAL) {
                    temporalCheck(results, support, key);
                }
            }
            WorldAnchorScenarios.run(results, support);
            results.run("structureCalibration", () -> {
                StructureCalibration.Result calibration = StructureCalibration.run(host);
                List<String> problems = new ArrayList<>();
                double yaw = calibration.correlation(StructureCalibration.SOBER_YAW2);
                if (!(yaw >= 0.9)) {
                    problems.add(String.format(Locale.ROOT, "sober_yaw2 structureCorrelation %.4f < 0.9: the metric is not usable", yaw));
                }
                if (!Files.isRegularFile(host.outputDir().resolve("calibration.json"))) {
                    problems.add("no calibration.json");
                }
                return problems;
            });
            String referenceDir = System.getProperty(ReferenceSheetScenario.REFERENCE_DIR_PROPERTY);
            if (referenceDir != null && Files.isDirectory(Path.of(referenceDir))) {
                results.run("referenceSheetsWritten", () -> referenceSheetsWritten(host));
            }
            results.run("referenceSheetsSkipCleanly", () -> {
                String saved = System.getProperty(ReferenceSheetScenario.REFERENCE_DIR_PROPERTY);
                System.clearProperty(ReferenceSheetScenario.REFERENCE_DIR_PROPERTY);
                try {
                    ReferenceSheetScenario.Result result = ReferenceSheetScenario.run(host);
                    return result.passed() && result.skipped() ? List.of() : List.of("without a reference dir: " + result);
                } finally {
                    if (saved != null) {
                        System.setProperty(ReferenceSheetScenario.REFERENCE_DIR_PROPERTY, saved);
                    }
                }
            });
        } catch (RuntimeException | AssertionError e) {
            results.record("run_completes", List.of("the effect scenarios stopped: " + e));
        } finally {
            try {
                EffectScene.tearDown(host);
            } catch (RuntimeException | AssertionError e) {
                results.record("tear_down", List.of("the scene was not removed: " + e));
            }
            results.finish();
        }
        return results;
    }

    /**
     * Builds every other scene variant and shoots its sober baseline ({@code baseline_<variant>}), which must not be
     * black or flat. The module tasks shoot their effects in these scenes.
     */
    private static List<String> variantBaselines(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        for (Variant variant : Variant.values()) {
            if (variant == Variant.DAY) {
                continue;
            }
            support.setUp(variant);
            if (variant == Variant.MOTION) {
                EffectScene.advanceMotion(support.host(), 20);
            }
            Image shot = support.baseline();
            double luminance = ImageMetrics.meanLuminance(shot);
            double std = ImageMetrics.lumaStd(shot);
            if (luminance <= MIN_LUMINANCE || std < 0.04) {
                problems.add(String.format(Locale.ROOT, "%s baseline is black or flat: mean luminance %.4f, luminance std %.4f",
                        variant, luminance, std));
            }
        }
        return problems;
    }

    private static List<String> referenceSheetsWritten(ScenarioHost host) {
        ReferenceSheetScenario.Result result = ReferenceSheetScenario.run(host);
        List<String> problems = new ArrayList<>(result.problems());
        for (Entry e : ReferenceFrames.load(ReferenceFrames.locate())) {
            if (EffectExpectations.implemented(e.key())) {
                Path sheet = ReferenceSheetScenario.sheetDir(host).resolve(ReferenceSheetScenario.sheetName(e) + ".png");
                if (!Files.isRegularFile(sheet)) {
                    problems.add("no reference sheet " + sheet);
                }
            }
        }
        return problems;
    }

    private static void screenChecks(PlaytestResults results, ScenarioSupport support, Image baseline, EffectKey key) {
        String id = key.id().getPath();
        Map<Float, Double> mse = new TreeMap<>();
        Image[] full = new Image[1];
        results.run(id + "/shots", () -> {
            for (float intensity : EffectExpectations.screenIntensities(key)) {
                Image shot = support.shot(key, intensity);
                mse.put(intensity, ImageMetrics.mse(shot, baseline));
                if (intensity == 1f) {
                    full[0] = shot;
                }
            }
            return List.of();
        });
        if (full[0] == null) {
            return;
        }
        // Shader time is frozen with the ticks: an oscillating term shows the phase of this time in every shot.
        float time = support.host().onClient(client -> moriz.orangesunshine.client.effect.ClientEffects.frame().timeSeconds());
        moriz.orangesunshine.OrangeSunshine.LOGGER.info("[playtest] {} mse by intensity {} at shader time {}", id, mse, time);
        results.run(id + "/zeroEqualsBaseline", () -> mse.get(0f) < ZERO_EQUALS_BASELINE ? List.of()
                : List.of(String.format(Locale.ROOT, "mse at 0 is %.3g >= %.0e", mse.get(0f), ZERO_EQUALS_BASELINE)));
        results.run(id + "/deterministic", () -> {
            double d = ImageMetrics.mse(full[0], support.shot(key, 1f));
            return d < DETERMINISTIC ? List.of() : List.of(String.format(Locale.ROOT, "two shots at 1 differ: mse %.3g", d));
        });
        results.run(id + "/visibleAtFull", () -> mse.get(1f) > VISIBLE_AT_FULL ? List.of()
                : List.of(String.format(Locale.ROOT, "mse at 1 is %.3g <= %.0e", mse.get(1f), VISIBLE_AT_FULL)));
        results.run(id + "/monotonic", () -> mse.get(0.25f) <= mse.get(0.5f) + MONOTONIC_SLACK && mse.get(0.5f) <= mse.get(1f) + MONOTONIC_SLACK
                ? List.of() : List.of("mse by intensity " + mse));
    }

    /** {@code key} at 1 under the scripted turn against the same turn without it. */
    private static void temporalCheck(PlaytestResults results, ScenarioSupport support, EffectKey key) {
        String id = key.id().getPath();
        results.run(id + "/visibleAtFull", () -> {
            support.clearOverrides();
            Image without = turnAndShoot(support, id.replace('/', '_') + "_turn_0");
            support.override(Map.of(key, 1f));
            Image with = turnAndShoot(support, id.replace('/', '_') + "_turn_1");
            support.clearOverrides();
            double d = ImageMetrics.mse(with, without);
            return d > VISIBLE_AT_FULL ? List.of() : List.of(String.format(Locale.ROOT, "mse under the turn is %.3g <= %.0e", d, VISIBLE_AT_FULL));
        });
    }

    private static Image turnAndShoot(ScenarioSupport support, String name) {
        ScenarioHost host = support.host();
        EffectScene.look(host, 0f, 10f);
        for (int frame = 1; frame <= TURN_FRAMES; frame++) {
            float yaw = frame * TURN_DEGREES_PER_FRAME;
            host.onClient(client -> {
                client.player.setYRot(yaw);
                return null;
            });
            host.waitFrames(1);
        }
        Image shot = support.shot(name);
        EffectScene.look(host, 0f, 10f);
        return shot;
    }
}
