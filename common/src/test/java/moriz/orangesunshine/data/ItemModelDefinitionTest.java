package moriz.orangesunshine.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Checks the client item model definitions ({@code assets/orangesunshine/items}) without
 * Minecraft. Since 1.21.4 the item definition selects the model, and the {@code overrides} of a
 * model JSON are ignored. A state such as "using" shows only when the item definition selects it.
 * The working directory of the test task is {@code common/}.
 */
class ItemModelDefinitionTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/orangesunshine");

    /**
     * The smoking items whose lit texture ({@code <id>_using}) is in art batch 1. The 1.20.1 models
     * selected it with the {@code orangesunshine:using} predicate: the holder uses this stack.
     * Vanilla {@code minecraft:using_item} tests the same.
     */
    @ParameterizedTest
    @ValueSource(strings = {"weed_joint", "peyote_joint", "cigarette", "obsidian_dust"})
    void usingStateShowsTheLitModel(String id) {
        JsonObject model = read(ASSETS.resolve("items/" + id + ".json")).getAsJsonObject("model");
        assertEquals("minecraft:condition", model.get("type").getAsString(), id + " type");
        assertEquals("minecraft:using_item", model.has("property") ? model.get("property").getAsString() : null, id + " property");
        assertEquals("orangesunshine:item/" + id + "_using", plainModel(model.getAsJsonObject("on_true")), id + " on_true");
        assertEquals("orangesunshine:item/" + id, plainModel(model.getAsJsonObject("on_false")), id + " on_false");
    }

    /**
     * FS 16.5: the bong and the rig show the filled sprite while they hold water. A stack holds
     * water when it has the {@code orangesunshine:water_charges} component, which an empty stack
     * does not have.
     */
    @ParameterizedTest
    @ValueSource(strings = {"bong", "rig"})
    void waterChargesSelectTheFilledModel(String id) {
        JsonObject model = read(ASSETS.resolve("items/" + id + ".json")).getAsJsonObject("model");
        assertEquals("minecraft:condition", model.get("type").getAsString(), id + " type");
        assertEquals("minecraft:has_component", model.has("property") ? model.get("property").getAsString() : null, id + " property");
        assertEquals("orangesunshine:water_charges", model.has("component") ? model.get("component").getAsString() : null, id + " component");
        assertEquals("orangesunshine:item/filled_" + id, plainModel(model.getAsJsonObject("on_true")), id + " on_true");
        assertEquals("orangesunshine:item/empty_" + id, plainModel(model.getAsJsonObject("on_false")), id + " on_false");
    }

    /**
     * RC-1: a drink container shows its filled sprite while it holds a fluid. The mod property
     * {@code orangesunshine:has_fluid} ({@code PSItemModelProperties.HasFluid}) reads the fluid
     * from the stack, not the presence of {@code minecraft:custom_data}. Both models keep the
     * fluid tint.
     */
    @ParameterizedTest
    @ValueSource(strings = {"bottle", "glass_chalice", "shot_glass", "stone_cup", "wooden_mug"})
    void fluidSelectsTheFilledModel(String id) {
        JsonObject model = read(ASSETS.resolve("items/" + id + ".json")).getAsJsonObject("model");
        assertEquals("minecraft:condition", model.get("type").getAsString(), id + " type");
        // Task 15 review minor M-2: the property reads the fluid, so unrelated custom data on an
        // empty container does not select the filled model.
        assertEquals("orangesunshine:has_fluid", model.has("property") ? model.get("property").getAsString() : null, id + " property");
        assertFalse(model.has("component"), id + " has no component field");
        JsonObject filled = model.getAsJsonObject("on_true");
        JsonObject empty = model.getAsJsonObject("on_false");
        assertEquals("orangesunshine:item/" + id + "_filled", plainModel(filled), id + " on_true");
        assertEquals("orangesunshine:item/" + id, plainModel(empty), id + " on_false");
        assertTrue(filled.has("tints") && filled.get("tints").toString().contains("\"orangesunshine:fluid\""), id + " filled model has the fluid tint");
    }

    /**
     * RC-1: the creative lattice crop items show the growth of their {@code age} block state
     * (the {@code minecraft:block_state} component, which also places that age).
     */
    @ParameterizedTest
    @ValueSource(strings = {"morning_glory_lattice", "wine_grape_lattice"})
    void blockStateAgeSelectsTheGrowthModel(String id) {
        JsonObject model = read(ASSETS.resolve("items/" + id + ".json")).getAsJsonObject("model");
        assertEquals("minecraft:select", model.get("type").getAsString(), id + " type");
        assertEquals("minecraft:block_state", model.get("property").getAsString(), id + " property");
        assertEquals("age", model.get("block_state_property").getAsString(), id + " block state property");
        List<String> cases = new ArrayList<>();
        for (JsonElement entry : model.getAsJsonArray("cases")) {
            JsonObject selectCase = entry.getAsJsonObject();
            cases.add(selectCase.get("when").getAsString() + "=" + plainModel(selectCase.getAsJsonObject("model")));
        }
        assertEquals(List.of("1=orangesunshine:item/" + id + "_1", "2=orangesunshine:item/" + id + "_2", "3=orangesunshine:item/" + id + "_3"),
                cases, id + " cases");
        assertEquals("orangesunshine:item/" + id + "_0", plainModel(model.getAsJsonObject("fallback")), id + " fallback");
    }

    /**
     * RC-1: the paper bag shows its contents. {@code PaperBagItem.setContents} sets custom model
     * data 1 (filled) or 2 (overflowing) and removes it for an empty bag.
     */
    @Test
    void customModelDataSelectsThePaperBagFill() {
        JsonObject model = read(ASSETS.resolve("items/paper_bag.json")).getAsJsonObject("model");
        assertEquals("minecraft:range_dispatch", model.get("type").getAsString(), "paper_bag type");
        assertEquals("minecraft:custom_model_data", model.get("property").getAsString(), "paper_bag property");
        List<String> entries = new ArrayList<>();
        for (JsonElement entry : model.getAsJsonArray("entries")) {
            JsonObject threshold = entry.getAsJsonObject();
            entries.add(threshold.get("threshold").getAsFloat() + "=" + plainModel(threshold.getAsJsonObject("model")));
        }
        assertEquals(List.of("1.0=orangesunshine:item/paper_bag_filled", "2.0=orangesunshine:item/paper_bag_overflowing"), entries, "paper_bag entries");
        assertEquals("orangesunshine:item/paper_bag", plainModel(model.getAsJsonObject("fallback")), "paper_bag fallback");
    }

    /** RC-1: no model keeps a legacy {@code overrides} list, which the game ignores since 1.21.4. */
    @Test
    void noModelHasLegacyOverrides() throws IOException {
        List<String> withOverrides = new ArrayList<>();
        try (Stream<Path> files = Files.walk(ASSETS.resolve("models"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                if (read(file).has("overrides")) {
                    withOverrides.add(ASSETS.resolve("models").relativize(file).toString());
                }
            }
        }
        assertEquals(List.of(), withOverrides, "models with legacy overrides");
    }

    @Test
    void everyModelInAnItemDefinitionExists() throws IOException {
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(ASSETS.resolve("items"))) {
            List<Path> definitions = files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
            assertFalse(definitions.isEmpty(), "item definitions in " + ASSETS.resolve("items"));
            for (Path definition : definitions) {
                List<String> models = new ArrayList<>();
                collectModels(read(definition), models);
                for (String model : models) {
                    if (model.startsWith("orangesunshine:")
                            && !Files.isRegularFile(ASSETS.resolve("models/" + model.substring("orangesunshine:".length()) + ".json"))) {
                        missing.add(definition.getFileName() + " -> " + model);
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), "missing models: " + missing);
    }

    /**
     * {@code orangesunshine:chemical} multiplies layer 0 by the compound colour. That is right for
     * the grey {@code compound_*} templates, but it recolours a drawn sprite, such as the approved
     * {@code orangesunshine_bottle} and {@code lsd_bottle} bottles of art batch 1.
     */
    @Test
    void chemicalTintOnlyOnCompoundTemplates() throws IOException {
        List<String> wrong = new ArrayList<>();
        try (Stream<Path> files = Files.list(ASSETS.resolve("items"))) {
            for (Path definition : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                JsonObject model = read(definition).getAsJsonObject("model");
                if (!model.has("tints") || !model.get("tints").toString().contains("\"orangesunshine:chemical\"")) {
                    continue;
                }
                String id = plainModel(model);
                JsonObject itemModel = id == null ? null
                        : read(ASSETS.resolve("models/" + id.substring("orangesunshine:".length()) + ".json"));
                String parent = itemModel != null && itemModel.has("parent") ? itemModel.get("parent").getAsString() : "";
                if (!parent.startsWith("orangesunshine:item/compound_")) {
                    wrong.add(definition.getFileName() + " (model parent " + parent + ")");
                }
            }
        }
        assertTrue(wrong.isEmpty(), "chemical tint on a model that is not a compound template: " + wrong);
    }

    private static String plainModel(JsonObject node) {
        if (node == null || !"minecraft:model".equals(node.get("type").getAsString())) {
            return null;
        }
        return node.get("model").getAsString();
    }

    private static void collectModels(JsonElement node, List<String> out) {
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            if (object.has("type") && "minecraft:model".equals(object.get("type").getAsString()) && object.has("model")) {
                out.add(object.get("model").getAsString());
            }
            object.entrySet().forEach(entry -> collectModels(entry.getValue(), out));
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectModels(element, out));
        }
    }

    private static JsonObject read(Path path) {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
