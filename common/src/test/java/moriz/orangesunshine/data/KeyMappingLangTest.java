package moriz.orangesunshine.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Final review D I-3: every key mapping and key category that a loader registers has an
 * {@code en_us.json} entry, so the Controls screen shows no raw key. The test reads the client
 * source of both loaders, without Minecraft. The working directory of the test task is
 * {@code common/}. The Fabric client playtest checks the same at runtime
 * ({@code key_mappings_translate}).
 */
class KeyMappingLangTest {
    private static final Path LANG = Path.of("src/main/resources/assets/orangesunshine/lang/en_us.json");
    private static final List<Path> LOADER_SOURCES = List.of(Path.of("../fabric/src/main/java"), Path.of("../neoforge/src/main/java"));

    /** {@code new KeyMapping("<name>"}: the translation key of a key mapping. */
    private static final Pattern MAPPING = Pattern.compile("new KeyMapping\\(\\s*\"([^\"]+)\"");
    /** {@code Category.register(OrangeSunshine.id("<path>"))}: vanilla labels it {@code key.category.orangesunshine.<path>}. */
    private static final Pattern CATEGORY = Pattern.compile("Category\\.register\\(\\s*OrangeSunshine\\.id\\(\\s*\"([^\"]+)\"\\s*\\)");

    @Test
    void everyKeyMappingAndCategoryHasALangKey() throws IOException {
        Set<String> keys = new TreeSet<>();
        Set<String> loaders = new TreeSet<>();
        for (Path root : LOADER_SOURCES) {
            assertTrue(Files.isDirectory(root), root + " exists");
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    String code = Files.readString(file);
                    Matcher mapping = MAPPING.matcher(code);
                    while (mapping.find()) {
                        keys.add(mapping.group(1));
                        loaders.add(root.toString());
                    }
                    Matcher category = CATEGORY.matcher(code);
                    while (category.find()) {
                        keys.add("key.category.orangesunshine." + category.group(1));
                    }
                }
            }
        }
        assertEquals(LOADER_SOURCES.size(), loaders.size(), "both loaders register a key mapping, found " + loaders);
        assertTrue(keys.contains("key.orangesunshine.debug") && keys.stream().anyMatch(key -> key.startsWith("key.category.")),
                "the scan finds the debug key and its category, got " + keys);
        JsonObject lang;
        try (Reader reader = Files.newBufferedReader(LANG)) {
            lang = JsonParser.parseReader(reader).getAsJsonObject();
        }
        assertEquals(Set.of(), keys.stream().filter(key -> !lang.has(key)).collect(java.util.stream.Collectors.toCollection(TreeSet::new)),
                "key mappings and categories without an en_us.json entry");
    }
}
