package moriz.orangesunshine.client.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.clienttest.ReferenceFrames.Entry;
import moriz.orangesunshine.client.effect.EffectOverrides;
import moriz.orangesunshine.effect.BreakthroughStyle;
import moriz.orangesunshine.effect.Effects;

/**
 * Reference sheets (Plan 4 Task 6, owner decision P4-R4): for each {@link ReferenceFrames} row whose key is
 * {@link EffectExpectations#implemented}, the module alone at 0.5 and at 1.0 in the row's scene beside the local
 * reference frame, written to {@code <outputDir>/reference/<loader>/<sheet>.png} with an {@code index.json}. The
 * reference root comes from {@value #REFERENCE_DIR_PROPERTY}. Without it the scenario logs one line and passes. The
 * sheets are for comparing by eye: nothing is asserted about the reference itself.
 */
public final class ReferenceSheetScenario {
    public static final String REFERENCE_DIR_PROPERTY = "orangesunshine.referenceDir";
    public static final String SKIPPED = "Reference sheets skipped: no reference dir";
    /** Sheet panel height. */
    static final int HEIGHT = 360;

    private ReferenceSheetScenario() {
    }

    /** {@code passed} is false when a row could not be shot or its reference frame is missing ({@code problems}). */
    public record Result(boolean passed, boolean skipped, List<Path> sheets, List<String> problems) {
    }

    /** The sheet file name of {@code entry} without {@code .png}: the key path with {@code _}, then the level or style. */
    public static String sheetName(Entry entry) {
        String name = entry.key().id().getPath().replace('/', '_');
        if (entry.level() > 0) {
            name += "_l" + entry.level();
        }
        if (entry.style() >= 0) {
            name += "_" + BreakthroughStyle.byOrdinal(entry.style()).getSerializedName();
        }
        return name;
    }

    public static Path sheetDir(ScenarioHost host) {
        return host.outputDir().resolve("reference").resolve(host.loader());
    }

    public static Result run(ScenarioHost host) {
        String property = System.getProperty(REFERENCE_DIR_PROPERTY);
        Path root = property == null || property.isBlank() ? null : Path.of(property);
        if (root == null || !Files.isDirectory(root)) {
            OrangeSunshine.LOGGER.info("[playtest] {}", SKIPPED);
            return new Result(true, true, List.of(), List.of());
        }
        List<Entry> entries = ReferenceFrames.load(ReferenceFrames.locate()).stream()
                .filter(e -> EffectExpectations.implemented(e.key()))
                .toList();
        Path dir = sheetDir(host);
        List<Path> sheets = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        JsonArray index = new JsonArray();
        ScenarioSupport support = new ScenarioSupport(host, "reference/" + host.loader() + "/shots");
        EffectScene.Variant scene = null;
        for (Entry entry : entries) {
            try {
                if (entry.variant() != scene) {
                    support.setUp(entry.variant());
                    scene = entry.variant();
                }
                Image baseline = support.baseline();
                float[] intensities = intensities(entry);
                Image game05 = shoot(support, entry, 0);
                Image game10 = shoot(support, entry, 1);
                Path referenceFile = root.resolve(entry.referencePath());
                if (!Files.isRegularFile(referenceFile)) {
                    problems.add(sheetName(entry) + ": no reference frame " + referenceFile);
                    continue;
                }
                Image reference = Image.read(referenceFile);
                Path sheet = dir.resolve(sheetName(entry) + ".png");
                ReferenceSheet.write(ReferenceSheet.compose(game05, game10, reference, HEIGHT), sheet);
                sheets.add(sheet);
                JsonObject item = new JsonObject();
                item.addProperty("module", entry.key().id().toString());
                item.addProperty("sheet", sheet.getFileName().toString());
                item.addProperty("variant", entry.variant().name());
                item.addProperty("level", entry.level());
                item.addProperty("style", entry.style() < 0 ? null : BreakthroughStyle.byOrdinal(entry.style()).getSerializedName());
                JsonArray values = new JsonArray();
                values.add(intensities[0]);
                values.add(intensities[1]);
                item.add("intensities", values);
                item.addProperty("reference", entry.referencePath());
                item.add("game05", metrics(game05, baseline));
                item.add("game10", metrics(game10, baseline));
                index.add(item);
            } catch (RuntimeException | AssertionError e) {
                problems.add(sheetName(entry) + ": " + e);
            } finally {
                host.onClient(client -> {
                    EffectOverrides.breakthrough(-1, 0, 0f);
                    return null;
                });
            }
        }
        if (!entries.isEmpty()) {
            EffectScene.tearDown(host);
        }
        JsonObject indexJson = new JsonObject();
        indexJson.addProperty("loader", host.loader());
        indexJson.add("sheets", index);
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("index.json"), new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(indexJson) + "\n",
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + dir.resolve("index.json"), e);
        }
        OrangeSunshine.LOGGER.info("[playtest] reference sheets ({}): {} of {} implemented rows written to {}", host.loader(), sheets.size(),
                entries.size(), dir);
        return new Result(problems.isEmpty(), false, sheets, problems);
    }

    /**
     * The two panel intensities: 0.5 and 1.0, or for a row with a level {@code L} of {@code N} the level midpoint
     * {@code (L - 0.5) / N} and the band end {@code L / N}. Breakthrough rows force the director instead (panel one:
     * ENTER at 0.5, panel two: the IMMERSED midpoint, phase 3 for DMT and ayahuasca).
     */
    static float[] intensities(Entry entry) {
        int n = EffectExpectations.levels(entry.key());
        if (entry.level() > 0 && n > 0) {
            return new float[] {(entry.level() - 0.5f) / n, (float) entry.level() / n};
        }
        return new float[] {0.5f, 1f};
    }

    private static Image shoot(ScenarioSupport support, Entry entry, int panel) {
        if (entry.key().equals(Effects.BREAKTHROUGH)) {
            int style = entry.style();
            BreakthroughStyle s = BreakthroughStyle.byOrdinal(style);
            int immersed = s == BreakthroughStyle.DMT || s == BreakthroughStyle.AYAHUASCA ? 3 : 2;
            support.clearOverrides();
            support.host().onClient(client -> {
                EffectOverrides.breakthrough(style, panel == 0 ? 1 : immersed, 0.5f);
                return null;
            });
            support.settle();
            return support.shot("visual_breakthrough_" + s.getSerializedName() + (panel == 0 ? "_enter" : "_immersed"));
        }
        return support.shot(entry.key(), intensities(entry)[panel]);
    }

    private static JsonObject metrics(Image shot, Image baseline) {
        JsonObject m = new JsonObject();
        m.addProperty("meanLuminance", ImageMetrics.meanLuminance(shot));
        m.addProperty("lumaStd", ImageMetrics.lumaStd(shot));
        m.addProperty("structureCorrelation", ImageMetrics.structureCorrelation(baseline, shot));
        return m;
    }
}
