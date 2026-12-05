package moriz.orangesunshine.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * FS 6.1: a printed blotter sheet shows one visible tab square per tab left. The item definition
 * is a vanilla {@code minecraft:range_dispatch} on {@code minecraft:custom_model_data} index 0,
 * which the sheet writes together with {@code orangesunshine:blotter_tabs}. The working directory
 * of the test task is {@code common/}.
 */
class BlotterSheetModelTest {
    private static final Path ITEMS = Path.of("src/main/resources/assets/orangesunshine/items");

    @Test
    void suffixPerTab() {
        assertEquals("_tabs_16", BlotterTabs.modelSuffix(16));
        assertEquals("_tabs_15", BlotterTabs.modelSuffix(15));
        assertEquals("_tabs_1", BlotterTabs.modelSuffix(1));
        assertThrows(IllegalArgumentException.class, () -> BlotterTabs.modelSuffix(0));
        assertThrows(IllegalArgumentException.class, () -> BlotterTabs.modelSuffix(BlotterTabs.FULL + 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"lsd_blotter_sheet", "orangesunshine_blotter_sheet", "nbome_blotter_sheet"})
    void itemModelThresholdsMatchStages(String id) throws IOException {
        JsonObject model = read(ITEMS.resolve(id + ".json")).getAsJsonObject().getAsJsonObject("model");
        assertEquals("minecraft:range_dispatch", model.get("type").getAsString(), id + " type");
        assertEquals("minecraft:custom_model_data", model.get("property").getAsString(), id + " property");
        assertEquals(0, model.has("index") ? model.get("index").getAsInt() : 0, id + " index");
        JsonArray entries = model.getAsJsonArray("entries");
        for (int tabs = 1; tabs <= BlotterTabs.FULL; tabs++) {
            JsonObject selected = null;
            float best = Float.NEGATIVE_INFINITY;
            for (JsonElement element : entries) {
                float threshold = element.getAsJsonObject().get("threshold").getAsFloat();
                if (threshold <= tabs && threshold > best) {
                    best = threshold;
                    selected = element.getAsJsonObject().getAsJsonObject("model");
                }
            }
            assertTrue(selected != null, id + " selects no entry for " + tabs + " tabs");
            assertEquals("orangesunshine:item/" + id + BlotterTabs.modelSuffix(tabs), plainModel(selected), id + " model for " + tabs + " tabs");
        }
        assertEquals("orangesunshine:item/" + id + BlotterTabs.modelSuffix(BlotterTabs.FULL),
                plainModel(model.getAsJsonObject("fallback")), id + " fallback");
    }

    private static String plainModel(JsonObject node) {
        assertEquals("minecraft:model", node.get("type").getAsString());
        return node.get("model").getAsString();
    }

    private static JsonElement read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader);
        }
    }
}
