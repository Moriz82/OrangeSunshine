package moriz.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;

/**
 * Checks that a release jar is the shippable artifact: not a dev jar, has the mod's assets,
 * data and mixin config, has the loader metadata, (Fabric) was remapped to intermediary, and
 * holds no test code.
 */
public final class JarVerifier {
    public enum Loader { FABRIC, NEOFORGE }

    /**
     * Test code that only dev runs load (ruling P2): the shared GameTests and client playtest
     * helpers, the loader GameTest registration, the Fabric client playtests (source set
     * {@code gametest}) and the NeoForge client playtest driver. Entry name prefixes. The loader
     * jar tasks exclude them (multiloader-loader.gradle), and a release jar with one of them, or
     * with a class that refers to one of them, fails verification.
     */
    public static final List<String> TEST_CODE = List.of(
            "moriz/orangesunshine/test/",
            "moriz/orangesunshine/client/clienttest/",
            "moriz/orangesunshine/fabric/FabricGameTests",
            "moriz/orangesunshine/fabric/clienttest/",
            "moriz/orangesunshine/neoforge/NeoForgeGameTests",
            "moriz/orangesunshine/neoforge/clienttest/",
            // The Fabric client playtest mixin config (source set gametest, ruling P4-R13).
            "orangesunshine-test.mixins.json");

    /** A Mojang class name. Remapped Fabric jars use intermediary names (net/minecraft/class_1937). */
    static final String MOJANG_LEVEL = "net/minecraft/world/level/Level";
    private static final byte[] MOJANG_LEVEL_BYTES = MOJANG_LEVEL.getBytes(StandardCharsets.UTF_8);
    private static final String GAMETEST_ENTRYPOINT = "\"fabric-gametest\"";

    private JarVerifier() {
    }

    /** Returns the problems found in {@code jar}. An empty list means the jar is OK. */
    public static List<String> verify(Path jar, Loader loader) {
        List<String> problems = new ArrayList<>();
        String fileName = jar.getFileName().toString();
        for (String devSuffix : List.of("-dev.jar", "-dev-shadow.jar")) {
            if (fileName.endsWith(devSuffix)) {
                problems.add(fileName + " is a dev jar (name ends in " + devSuffix + ")");
            }
        }

        try (JarFile file = new JarFile(jar.toFile())) {
            List<String> names = Collections.list(file.entries()).stream().map(ZipEntry::getName).toList();
            requirePrefix(names, "assets/orangesunshine/", problems);
            requirePrefix(names, "data/orangesunshine/recipe/", problems);
            requireEntry(names, "orangesunshine.mixin.json", problems);
            rejectTestCode(file, names, problems);

            switch (loader) {
                case FABRIC -> {
                    requireEntry(names, "fabric.mod.json", problems);
                    rejectGameTestEntrypoint(file, problems);
                    requireIntermediaryNamespace(file.getManifest(), problems);
                    for (String name : names) {
                        if (name.endsWith(".class") && contains(read(file, name), MOJANG_LEVEL_BYTES)) {
                            problems.add(name + " contains the Mojang name " + MOJANG_LEVEL + " (jar is not remapped)");
                        }
                    }
                }
                case NEOFORGE -> requireEntry(names, "META-INF/neoforge.mods.toml", problems);
            }
        } catch (IOException e) {
            problems.add("cannot read " + jar + ": " + e);
        }
        return problems;
    }

    /**
     * Rejects test classes and classes that refer to them. The JVM resolves a reference to a
     * missing class only when the code runs, so such a jar loads and fails later.
     */
    private static void rejectTestCode(JarFile file, List<String> names, List<String> problems) throws IOException {
        for (String name : names) {
            if (TEST_CODE.stream().anyMatch(name::startsWith)) {
                problems.add(name + " is test code (dev runs only)");
            } else if (name.endsWith(".class")) {
                byte[] bytes = read(file, name);
                for (String prefix : TEST_CODE) {
                    if (contains(bytes, prefix.getBytes(StandardCharsets.UTF_8))) {
                        problems.add(name + " refers to test code " + prefix);
                    }
                }
            }
        }
    }

    // Fabric Loader resolves every entrypoint class it finds in fabric.mod.json.
    private static void rejectGameTestEntrypoint(JarFile file, List<String> problems) throws IOException {
        if (file.getEntry("fabric.mod.json") == null) {
            return;
        }
        if (new String(read(file, "fabric.mod.json"), StandardCharsets.UTF_8).contains(GAMETEST_ENTRYPOINT)) {
            problems.add("fabric.mod.json declares a fabric-gametest entrypoint (test code is not in the release jar)");
        }
    }

    private static void requirePrefix(List<String> names, String prefix, List<String> problems) {
        if (names.stream().noneMatch(name -> name.startsWith(prefix))) {
            problems.add("missing " + prefix);
        }
    }

    private static void requireEntry(List<String> names, String name, List<String> problems) {
        if (!names.contains(name)) {
            problems.add("missing " + name);
        }
    }

    // Loom remaps mixin annotations at jar-remap time, so a Fabric release jar has no refmap
    // (ruling R9). The manifest namespace shows that remapJar produced this jar.
    private static void requireIntermediaryNamespace(Manifest manifest, List<String> problems) {
        String namespace = manifest == null ? null : manifest.getMainAttributes().getValue("Fabric-Mapping-Namespace");
        if (!"intermediary".equals(namespace)) {
            problems.add("manifest Fabric-Mapping-Namespace is " + namespace + ", expected intermediary");
        }
    }

    private static byte[] read(JarFile file, String name) throws IOException {
        try (InputStream in = file.getInputStream(file.getEntry(name))) {
            return in.readAllBytes();
        }
    }

    /** True if {@code bytes} contain {@code needle}. Class files keep names as UTF-8 constants. */
    private static boolean contains(byte[] bytes, byte[] needle) {
        outer:
        for (int i = 0; i <= bytes.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (bytes[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
