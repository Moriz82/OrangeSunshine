package moriz.orangesunshine.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
 * Client keys that the game looks up by id, checked without Minecraft from the source tree (the
 * working directory of the test task is {@code common/}).
 */
class AssetKeysTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path SOUNDS = RESOURCES.resolve("assets/orangesunshine/sounds.json");
    private static final Path LANG = RESOURCES.resolve("assets/orangesunshine/lang/en_us.json");
    private static final Path PS_SOUNDS = Path.of("src/main/java/moriz/orangesunshine/PSSounds.java");
    private static final Pattern REGISTER = Pattern.compile("register\\(\"([a-z0-9_./]+)\"\\)");
    /** Namespaces whose item tags need a name of the mod (vanilla names its own tags). */
    private static final Set<String> NAMED_NAMESPACES = Set.of("c", "orangesunshine");

    /**
     * RC-30: every sound event that {@code PSSounds} registers has an entry in
     * {@code sounds.json}. Without it the client logs {@code Missing sound for event} and plays
     * nothing.
     */
    @Test
    void everySoundEventHasASoundsJsonEntry() throws IOException {
        Matcher matcher = REGISTER.matcher(Files.readString(PS_SOUNDS));
        Set<String> events = new TreeSet<>();
        while (matcher.find()) {
            events.add(matcher.group(1));
        }
        assertTrue(events.size() > 20, "PSSounds registers its sound events, found " + events);
        JsonObject sounds = read(SOUNDS);
        events.removeIf(sounds::has);
        assertEquals(Set.of(), events, "sound events without a sounds.json entry");
    }

    /**
     * RC-32: every item tag that the mod ships in the {@code c} or {@code orangesunshine}
     * namespace has the name {@code tag.item.<namespace>.<path with dots>} in {@code en_us.json}.
     * Recipe viewers show it, and Fabric API warns about each tag without one.
     */
    @Test
    void everyItemTagHasAName() throws IOException {
        JsonObject lang = read(LANG);
        List<String> missing = new ArrayList<>();
        int tags = 0;
        for (String namespace : NAMED_NAMESPACES) {
            Path dir = RESOURCES.resolve("data/" + namespace + "/tags/item");
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                    tags++;
                    String path = dir.relativize(file).toString().replace('\\', '/');
                    String key = "tag.item." + namespace + "." + path.substring(0, path.length() - ".json".length()).replace('/', '.');
                    if (!lang.has(key)) {
                        missing.add(key);
                    }
                }
            }
        }
        assertTrue(tags > 20, "the mod ships item tags, found " + tags);
        assertEquals(List.of(), missing, "item tags without a name");
    }

    private static JsonObject read(Path path) {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
