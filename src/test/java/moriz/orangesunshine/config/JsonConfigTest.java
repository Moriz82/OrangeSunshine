package moriz.orangesunshine.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
