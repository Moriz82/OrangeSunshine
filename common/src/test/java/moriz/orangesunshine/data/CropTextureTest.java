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
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Checks without Minecraft that each crop age shows a texture of its own crop. A blockstate with
 * {@code age=} variants is a crop. Every texture of every model it selects must start with the
 * crop's stem: the block id without {@code _plant} or {@code _crop}. The capture of
 * {@code tomatoes} at age 0 to 4 showed jimsonweed seedlings, which this test catches. The working
 * directory of the test task is {@code common/}.
 */
class CropTextureTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/orangesunshine");

    /**
     * Crops that may show another crop's texture, with the reason. The list is exact: the test fails
     * if an entry no longer borrows a texture.
     */
    private static final Map<String, String> SHARED = Map.of(
            "belladonna", "jimsonweed");

    @Test
    void everyCropAgeShowsItsOwnCropTexture() {
        List<String> problems = new ArrayList<>();
        Map<String, Boolean> sharedUsed = new TreeMap<>();
        for (Path file : blockstates()) {
            JsonObject variants = read(file).getAsJsonObject().getAsJsonObject("variants");
            if (variants == null || variants.keySet().stream().noneMatch(key -> key.contains("age="))) {
                continue;
            }
            String block = file.getFileName().toString().replace(".json", "");
            String stem = block.replaceAll("_(plant|crop)$", "");
            for (Map.Entry<String, JsonElement> variant : variants.entrySet()) {
                for (String texture : textures(variant.getValue())) {
                    String name = texture.substring(texture.lastIndexOf('/') + 1);
                    if (name.startsWith(stem)) {
                        continue;
                    }
                    String shared = SHARED.get(block);
                    if (shared != null && name.startsWith(shared)) {
                        sharedUsed.put(block, true);
                    } else {
                        problems.add(block + "[" + variant.getKey() + "] shows " + texture);
                    }
                }
            }
        }
        assertEquals(List.of(), problems, "crop ages that show another crop's texture");
        SHARED.keySet().forEach(block -> assertTrue(sharedUsed.containsKey(block),
                block + " is in SHARED but shows only its own textures: remove it"));
    }

    @Test
    void guardSeesTheCrops() {
        assertFalse(blockstates().isEmpty(), "no blockstates found under " + ASSETS.toAbsolutePath());
    }

    /** The texture ids of the models that one variant (an object or a list of weighted objects) selects. */
    private static List<String> textures(JsonElement variant) {
        List<String> out = new ArrayList<>();
        List<JsonElement> models = new ArrayList<>();
        if (variant.isJsonArray()) {
            variant.getAsJsonArray().forEach(models::add);
        } else {
            models.add(variant);
        }
        for (JsonElement model : models) {
            String id = model.getAsJsonObject().get("model").getAsString();
            String path = id.substring(id.indexOf(':') + 1);
            Path modelFile = ASSETS.resolve("models/" + path + ".json");
            assertTrue(Files.isRegularFile(modelFile), "missing model " + id);
            JsonObject textures = read(modelFile).getAsJsonObject().getAsJsonObject("textures");
            if (textures != null) {
                textures.entrySet().stream()
                        .map(entry -> entry.getValue().getAsString())
                        .filter(texture -> !texture.startsWith("#"))
                        .forEach(out::add);
            }
        }
        return out;
    }

    private static List<Path> blockstates() {
        try (Stream<Path> files = Files.list(ASSETS.resolve("blockstates"))) {
            return files.filter(file -> file.toString().endsWith(".json")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static JsonElement read(Path file) {
        try (Reader reader = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
