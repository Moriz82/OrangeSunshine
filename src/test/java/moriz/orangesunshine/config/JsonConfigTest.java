package moriz.orangesunshine.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.JsonParser;

class JsonConfigTest {
    static class TestConfig {
        int value = 42;
    }

    @Test void corruptFileFallsBackToDefaults(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        Files.writeString(file, "{ not json");
        var loader = new JsonConfig.Loader<>(file, TestConfig::new);
        assertEquals(new TestConfig().value, loader.getData().value);
        assertDoesNotThrow(() -> JsonParser.parseString(Files.readString(file)));
    }

    @Test void missingFileIsCreatedWithDefaults(@TempDir Path dir) {
        Path file = dir.resolve("orangesunshine.json");
        new JsonConfig.Loader<>(file, TestConfig::new).getData();
        assertTrue(Files.exists(file));
    }
}
