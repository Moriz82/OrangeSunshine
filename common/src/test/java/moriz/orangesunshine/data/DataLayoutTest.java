package moriz.orangesunshine.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Checks the data pack layout and recipe JSON against the 1.21.11 format, without Minecraft.
 * The working directory of the test task is {@code common/}.
 */
class DataLayoutTest {
    private static final Path DATA_ROOT = Path.of("src/main/resources/data");
    private static final Path DATA = DATA_ROOT.resolve("orangesunshine");

    /** Folders that 1.21 renamed to the singular form. */
    private static final List<String> LEGACY_FOLDERS = List.of(
            "recipes", "loot_tables", "advancements", "structures", "predicates", "item_modifiers", "functions",
            "tags/items", "tags/blocks", "tags/fluids", "tags/entity_types", "tags/game_events", "tags/functions");

    /** Recipe types whose {@code result} is a fluid (FluidIngredient or FluidModifyingResult), not an item stack. */
    private static final Set<String> FLUID_RESULT_TYPES = Set.of(
            "orangesunshine:fill_receptical", "orangesunshine:mashing", "orangesunshine:smelting_receptical");

    @Test
    void noLegacyPluralFolders() {
        for (String d : List.of("recipes", "loot_tables", "advancements", "structures", "tags/items", "tags/blocks")) {
            assertFalse(Files.exists(DATA.resolve(d)), d);
        }
    }

    @Test
    void noLegacyPluralFoldersInAnyNamespace() throws IOException {
        try (Stream<Path> namespaces = Files.list(DATA_ROOT)) {
            for (Path namespace : namespaces.filter(Files::isDirectory).toList()) {
                for (String d : LEGACY_FOLDERS) {
                    assertFalse(Files.exists(namespace.resolve(d)), DATA_ROOT.relativize(namespace.resolve(d)).toString());
                }
            }
        }
    }

    @Test
    void recipesUseItemIdStrings() {
        forEachRecipe(json -> assertFalse(json.toString().contains("\"item\":"), json.get("type").toString()));
    }

    @Test
    void recipeResultsUseId() {
        forEachRecipe(json -> {
            if (FLUID_RESULT_TYPES.contains(json.get("type").getAsString())) {
                return;
            }
            for (String key : List.of("result", "output")) {
                if (json.has(key) && json.get(key).isJsonObject()) {
                    assertTrue(json.getAsJsonObject(key).has("id"), json.get("type") + " " + key);
                }
            }
        });
    }

    private static void forEachRecipe(Consumer<JsonObject> check) {
        Path recipes = DATA.resolve("recipe");
        assertTrue(Files.isDirectory(recipes), recipes + " exists");
        try (Stream<Path> files = Files.walk(recipes)) {
            List<Path> json = files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
            assertFalse(json.isEmpty(), "recipes in " + recipes);
            for (Path file : json) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    check.accept(JsonParser.parseReader(reader).getAsJsonObject());
                } catch (AssertionError e) {
                    throw new AssertionError(DATA.relativize(file) + ": " + e.getMessage(), e);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
