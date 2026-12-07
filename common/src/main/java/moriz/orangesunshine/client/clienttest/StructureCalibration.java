package moriz.orangesunshine.client.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.effect.EffectCategory;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;

/**
 * The structure calibration of {@code docs/effect-library.md} section 4.4 (Plan 4 Task 6). Against the sober
 * {@code DAY} baseline it measures {@link ImageMetrics#structureCorrelation} for the baseline after a 2 degree yaw,
 * each listed heavy-weight module alone, the stack of every non-breakthrough visual module at 1 and a noise image,
 * and writes {@code <outputDir>/calibration.json}. {@code T_vis} is the lowest world-visible measurement minus 0.05,
 * rounded down to 0.05, over the modules that are {@link EffectExpectations#implemented} (and the stack once one
 * is). Until a listed module is implemented no {@code T_vis} is derived and {@link Thresholds} stays provisional.
 */
public final class StructureCalibration {
    public static final String SOBER_YAW2 = "sober_yaw2";
    public static final String STACK = "stack_all";
    public static final String NOISE = "noise";
    /** Visual disconnection is measured at its capped level 3: the top of the level-3 band. */
    private static final float DISCONNECTION_LEVEL_3 = 0.75f;
    /** The listed heavy-weight modules, in library order. */
    public static final List<EffectKey> MODULES = List.of(Effects.VISUAL_DRIFTING, Effects.DOUBLE_VISION, Effects.ENVIRONMENTAL_CUBISM,
            Effects.ENVIRONMENTAL_ORBISM, Effects.RECURSION, Effects.SYMMETRICAL_TEXTURE_REPETITION, Effects.GEOMETRY,
            Effects.VISUAL_DISCONNECTION, Effects.VISUAL_ACUITY_SUPPRESSION, Effects.TEXTURE_LIQUIDATION);

    private StructureCalibration() {
    }

    /** One case: the metrics of its shot and whether it counts for {@code T_vis}. */
    public record Measure(String name, double structureCorrelation, double meanLuminance, double lumaStd, boolean implemented) {
    }

    /** All cases in order and the derived {@code T_vis}, {@code NaN} when no listed module is implemented. */
    public record Result(Map<String, Measure> cases, double derivedTVis, Path file) {
        public double correlation(String name) {
            Measure m = cases.get(name);
            if (m == null) {
                throw new IllegalArgumentException("no calibration case " + name);
            }
            return m.structureCorrelation();
        }
    }

    public static Result run(ScenarioHost host) {
        ScenarioSupport support = new ScenarioSupport(host, "effects/" + host.loader() + "/calibration");
        support.setUp(Variant.DAY);
        Image baseline = support.baseline();
        Map<String, Measure> cases = new LinkedHashMap<>();
        EffectScene.look(host, 2f, 10f);
        cases.put(SOBER_YAW2, measure(SOBER_YAW2, baseline, support.shot(SOBER_YAW2), true));
        EffectScene.look(host, 0f, 10f);
        boolean anyImplemented = false;
        for (EffectKey key : MODULES) {
            float intensity = key.equals(Effects.VISUAL_DISCONNECTION) ? DISCONNECTION_LEVEL_3 : 1f;
            boolean implemented = EffectExpectations.implemented(key);
            anyImplemented |= implemented;
            String name = key.id().getPath().replace('/', '_');
            cases.put(name, measure(name, baseline, support.shot(key, intensity), implemented));
        }
        Map<EffectKey, Float> stack = new HashMap<>();
        for (EffectKey key : Effects.all()) {
            if (key.category() == EffectCategory.VISUAL && !key.equals(Effects.BREAKTHROUGH)) {
                stack.put(key, 1f);
            }
        }
        support.override(stack);
        cases.put(STACK, measure(STACK, baseline, support.shot(STACK), anyImplemented));
        support.clearOverrides();
        cases.put(NOISE, measure(NOISE, baseline, noise(baseline.width(), baseline.height(), 1), false));

        double lowest = Double.NaN;
        for (Measure m : cases.values()) {
            if (m.implemented() && !m.name().equals(SOBER_YAW2) && !(m.structureCorrelation() >= lowest)) {
                lowest = m.structureCorrelation();
            }
        }
        double tVis = Double.isNaN(lowest) ? Double.NaN : Math.floor((lowest - 0.05) / 0.05 + 1e-9) * 0.05;
        Path file = host.outputDir().resolve("calibration.json");
        write(file, host.loader(), cases, tVis);
        OrangeSunshine.LOGGER.info("[playtest] structure calibration ({}): sober_yaw2 {}, noise {}, derived T_vis {}, written to {}",
                host.loader(), cases.get(SOBER_YAW2).structureCorrelation(), cases.get(NOISE).structureCorrelation(),
                Double.isNaN(tVis) ? "none (no listed module implemented)" : tVis, file);
        return new Result(cases, tVis, file);
    }

    private static Measure measure(String name, Image baseline, Image shot, boolean implemented) {
        return new Measure(name, ImageMetrics.structureCorrelation(baseline, shot), ImageMetrics.meanLuminance(shot),
                ImageMetrics.lumaStd(shot), implemented);
    }

    /** Per-pixel random colours from {@code seed}. */
    static Image noise(int width, int height, long seed) {
        Random random = new Random(seed);
        int[] px = new int[width * height];
        for (int i = 0; i < px.length; i++) {
            px[i] = 0xFF000000 | random.nextInt(0x1000000);
        }
        return new Image(width, height, px);
    }

    private static void write(Path file, String loader, Map<String, Measure> cases, double tVis) {
        JsonObject root = new JsonObject();
        root.addProperty("loader", loader);
        root.addProperty("baseline", "sober DAY");
        JsonArray array = new JsonArray();
        for (Measure m : cases.values()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("case", m.name());
            entry.addProperty("structureCorrelation", m.structureCorrelation());
            entry.addProperty("meanLuminance", m.meanLuminance());
            entry.addProperty("lumaStd", m.lumaStd());
            entry.addProperty("implemented", m.implemented());
            array.add(entry);
        }
        root.add("cases", array);
        if (Double.isNaN(tVis)) {
            root.add("derivedTVis", null);
        } else {
            root.addProperty("derivedTVis", tVis);
        }
        root.addProperty("tVis", Thresholds.T_VIS);
        root.addProperty("tHide", Thresholds.T_HIDE);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(root) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + file, e);
        }
    }
}
