package moriz.orangesunshine.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.JsonParser;

import moriz.orangesunshine.platform.WorldgenHelper.BiomeFilter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

class JsonConfigTest {
    static class TestConfig {
        int value = 42;
    }

    static class BiomeConfig {
        String[] biomes = {"minecraft:plains"};
    }

    private static int savedValue(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("value").getAsInt();
    }

    @Test void corruptFileFallsBackToDefaults(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        Files.writeString(file, "{ not json");
        var loader = new JsonConfig.Loader<>(file, TestConfig::new);
        assertEquals(42, loader.getData().value);
        assertEquals(42, savedValue(file));
    }

    @Test void missingFileIsCreatedWithDefaults(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        var loader = new JsonConfig.Loader<>(file, TestConfig::new);
        assertEquals(42, loader.getData().value);
        assertEquals(42, savedValue(file));
    }

    @Test void corruptFileIsBackedUpBeforeTheDefaultsAreWritten(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        byte[] original = "{ \"value\": 7, oops".getBytes(StandardCharsets.UTF_8);
        Files.write(file, original);

        var loader = new JsonConfig.Loader<>(file, TestConfig::new);
        assertEquals(42, loader.getData().value);
        assertEquals(42, savedValue(file));
        assertArrayEquals(original, Files.readAllBytes(dir.resolve("orangesunshine.json.bak")));
    }

    @Test void anExistingBackupIsNotOverwritten(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        byte[] olderBackup = "older backup".getBytes(StandardCharsets.UTF_8);
        Files.write(dir.resolve("orangesunshine.json.bak"), olderBackup);
        byte[] original = "{ not json".getBytes(StandardCharsets.UTF_8);
        Files.write(file, original);

        new JsonConfig.Loader<>(file, TestConfig::new).getData();
        assertArrayEquals(olderBackup, Files.readAllBytes(dir.resolve("orangesunshine.json.bak")));
        assertArrayEquals(original, Files.readAllBytes(dir.resolve("orangesunshine.json.bak.1")));
    }

    @Test void validFileMakesNoBackup(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        Files.writeString(file, "{ \"value\": 7 }");
        assertEquals(7, new JsonConfig.Loader<>(file, TestConfig::new).getData().value);
        assertFalse(Files.exists(dir.resolve("orangesunshine.json.bak")));
    }

    /**
     * A biome entry with characters that an identifier cannot have is skipped with a warning.
     * It does not stop the game, and the valid entries of the same list still apply.
     */
    @Test void badBiomeIdentifierInTheConfigIsSkipped(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        Files.writeString(file, "{ \"biomes\": [\"Minecraft:plains\", \"snowy plains\", \"#Bad Tag\", \"minecraft:desert\", \"#c:is_hot\"] }");
        String[] entries = new JsonConfig.Loader<>(file, BiomeConfig::new).getData().biomes;
        assertEquals(5, entries.length);

        BiomeFilter filter = BiomeSelector.compile(entries, null, BiomeFilter.biomes());
        assertEquals(Set.of(ResourceKey.create(Registries.BIOME, Identifier.parse("minecraft:desert"))), filter.configBiomes());
        assertEquals(Set.of(TagKey.create(Registries.BIOME, Identifier.parse("c:is_hot"))), filter.configTags());
        assertTrue(filter.excludeBiomes().isEmpty());
    }
}
