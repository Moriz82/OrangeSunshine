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
    @ValueSource(strings = {"weed_joint", "peyote_joint", "cigarette"})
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
