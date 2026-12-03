package moriz.build;

import static moriz.build.JarVerifier.Loader.FABRIC;
import static moriz.build.JarVerifier.Loader.NEOFORGE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JarVerifierTest {
    private static final String INTERMEDIARY_MANIFEST =
            "Manifest-Version: 1.0\r\nFabric-Mapping-Namespace: intermediary\r\n\r\n";

    @Test
    void devJarIsRejected(@TempDir Path d) {
        var jar = zip(d, "orangesunshine-fabric-1.21.11-dev.jar", Map.of("fabric.mod.json", "{}"));
        assertFalse(JarVerifier.verify(jar, FABRIC).isEmpty());
    }

    @Test
    void devShadowJarIsRejected(@TempDir Path d) {
        var jar = zip(d, "orangesunshine-neoforge-1.21.11-dev-shadow.jar", completeNeoForgeEntries());
        assertTrue(JarVerifier.verify(jar, NEOFORGE).stream().anyMatch(p -> p.contains("-dev-shadow.jar")));
    }

    @Test
    void jarWithoutAssetsIsRejected(@TempDir Path d) {
        var jar = zip(d, "x.jar", Map.of("fabric.mod.json", "{}", "data/orangesunshine/recipe/a.json", "{}"));
        assertTrue(JarVerifier.verify(jar, FABRIC).stream().anyMatch(p -> p.contains("assets/orangesunshine")));
    }

    @Test
    void jarWithoutRecipeFolderIsRejected(@TempDir Path d) {
        var entries = completeNeoForgeEntries();
        entries.remove("data/orangesunshine/recipe/a.json");
        entries.put("data/orangesunshine/recipes/a.json", "{}");
        var jar = zip(d, "x.jar", entries);
        assertEquals(List.of("missing data/orangesunshine/recipe/"), JarVerifier.verify(jar, NEOFORGE));
    }

    @Test
    void jarWithoutMixinConfigIsRejected(@TempDir Path d) {
        var entries = completeNeoForgeEntries();
        entries.remove("orangesunshine.mixin.json");
        var jar = zip(d, "x.jar", entries);
        assertEquals(List.of("missing orangesunshine.mixin.json"), JarVerifier.verify(jar, NEOFORGE));
    }

    @Test
    void mojangNamedClassIsRejectedForFabric(@TempDir Path d) {
        var entries = completeFabricEntries();
        entries.put("moriz/orangesunshine/Unmapped.class", classBytes("Lnet/minecraft/world/level/Level;"));
        var jar = zip(d, "x.jar", entries);
        assertEquals(
                List.of("moriz/orangesunshine/Unmapped.class contains the Mojang name net/minecraft/world/level/Level (jar is not remapped)"),
                JarVerifier.verify(jar, FABRIC));
    }

    @Test
    void fabricJarWithoutIntermediaryNamespaceIsRejected(@TempDir Path d) {
        var entries = completeFabricEntries();
        entries.put("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nFabric-Mapping-Namespace: named\r\n\r\n");
        var jar = zip(d, "x.jar", entries);
        assertTrue(JarVerifier.verify(jar, FABRIC).stream().anyMatch(p -> p.contains("Fabric-Mapping-Namespace")));
    }

    @Test
    void fabricJarWithoutModJsonIsRejected(@TempDir Path d) {
        var entries = completeFabricEntries();
        entries.remove("fabric.mod.json");
        var jar = zip(d, "x.jar", entries);
        assertEquals(List.of("missing fabric.mod.json"), JarVerifier.verify(jar, FABRIC));
    }

    @Test
    void completeFabricJarPasses(@TempDir Path d) {
        var jar = zip(d, "orangesunshine-fabric-1.21.11-1.0.0.jar", completeFabricEntries());
        assertEquals(List.of(), JarVerifier.verify(jar, FABRIC));
    }

    @Test
    void neoForgeJarWithoutModsTomlIsRejected(@TempDir Path d) {
        var entries = completeNeoForgeEntries();
        entries.remove("META-INF/neoforge.mods.toml");
        var jar = zip(d, "x.jar", entries);
        assertEquals(List.of("missing META-INF/neoforge.mods.toml"), JarVerifier.verify(jar, NEOFORGE));
    }

    @Test
    void completeNeoForgeJarPasses(@TempDir Path d) {
        var jar = zip(d, "orangesunshine-neoforge-1.21.11-1.0.0.jar", completeNeoForgeEntries());
        assertEquals(List.of(), JarVerifier.verify(jar, NEOFORGE));
    }

    @Test
    void mojangNamesAreAllowedForNeoForge(@TempDir Path d) {
        var entries = completeNeoForgeEntries();
        entries.put("moriz/orangesunshine/Named.class", classBytes("Lnet/minecraft/world/level/Level;"));
        var jar = zip(d, "x.jar", entries);
        assertEquals(List.of(), JarVerifier.verify(jar, NEOFORGE));
    }

    private static Map<String, Object> commonEntries() {
        var entries = new LinkedHashMap<String, Object>();
        entries.put("assets/orangesunshine/lang/en_us.json", "{}");
        entries.put("data/orangesunshine/recipe/a.json", "{}");
        entries.put("orangesunshine.mixin.json", "{}");
        return entries;
    }

    private static Map<String, Object> completeFabricEntries() {
        var entries = commonEntries();
        entries.put("META-INF/MANIFEST.MF", INTERMEDIARY_MANIFEST);
        entries.put("fabric.mod.json", "{}");
        entries.put("moriz/orangesunshine/Mapped.class", classBytes("Lnet/minecraft/class_1937;"));
        return entries;
    }

    private static Map<String, Object> completeNeoForgeEntries() {
        var entries = commonEntries();
        entries.put("META-INF/neoforge.mods.toml", "modLoader = \"javafml\"");
        return entries;
    }

    /** Class-file-like bytes: the magic number followed by a constant pool UTF-8 entry. */
    private static byte[] classBytes(String utf8Constant) {
        byte[] text = utf8Constant.getBytes(StandardCharsets.UTF_8);
        byte[] bytes = new byte[4 + 1 + 2 + text.length];
        bytes[0] = (byte) 0xCA;
        bytes[1] = (byte) 0xFE;
        bytes[2] = (byte) 0xBA;
        bytes[3] = (byte) 0xBE;
        bytes[4] = 1; // CONSTANT_Utf8 tag
        bytes[5] = (byte) (text.length >> 8);
        bytes[6] = (byte) text.length;
        System.arraycopy(text, 0, bytes, 7, text.length);
        return bytes;
    }

    /** Writes a zip named {@code name} in {@code dir}. Values are Strings (UTF-8) or byte arrays. */
    private static Path zip(Path dir, String name, Map<String, ?> entries) {
        Path jar = dir.resolve(name);
        try (OutputStream out = Files.newOutputStream(jar); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (var entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                Object value = entry.getValue();
                zip.write(value instanceof byte[] b ? b : value.toString().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return jar;
    }
}
