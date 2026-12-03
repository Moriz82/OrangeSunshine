package moriz.orangesunshine.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameplay;

/**
 * NeoForge reads furnace fuel and compost chances only from data maps. The mod ships them as
 * hand-written JSON in the NeoForge module, and this test fails if they differ from
 * {@link PSGameplay#FUELS} and {@link PSGameplay#COMPOSTABLES}, which Fabric registers.
 * The working directory of the test task is {@code common/}.
 */
class NeoForgeDataMapsTest {
    private static final Path DATA_MAPS = Path.of("../neoforge/src/main/resources/data/neoforge/data_maps/item");

    @Test
    void furnaceFuelsMatchPSGameplay() throws IOException {
        Map<String, Integer> expected = new TreeMap<>();
        PSGameplay.FUELS.forEach(fuel -> expected.put(id(fuel.item()), fuel.burnTicks()));
        assertEquals(expected, values("furnace_fuels.json", value -> value.getAsJsonObject().get("burn_time").getAsInt()));
    }

    @Test
    void compostablesMatchPSGameplay() throws IOException {
        Map<String, Float> expected = new TreeMap<>();
        PSGameplay.COMPOSTABLES.forEach(compostable -> expected.put(id(compostable.item()), compostable.chance()));
        assertEquals(expected, values("compostables.json", value -> value.getAsJsonObject().get("chance").getAsFloat()));
    }

    private static String id(String path) {
        return OrangeSunshine.MOD_ID + ":" + path;
    }

    /** The {@code values} of a data map file, sorted by id. The file must not replace other mods' entries. */
    private static <T> Map<String, T> values(String file, Function<JsonElement, T> reader) throws IOException {
        JsonObject json;
        try (Reader in = Files.newBufferedReader(DATA_MAPS.resolve(file))) {
            json = JsonParser.parseReader(in).getAsJsonObject();
        }
        assertFalse(json.has("replace") && json.get("replace").getAsBoolean(), file + " replaces the data map");
        assertFalse(json.has("remove"), file + " removes entries");
        Map<String, T> values = new TreeMap<>();
        json.getAsJsonObject("values").entrySet().forEach(entry -> values.put(entry.getKey(), reader.apply(entry.getValue())));
        return values;
    }
}
