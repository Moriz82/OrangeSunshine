package moriz.orangesunshine.effect;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class EffectPackageIsServerSafeTest {
    private static final List<String> FORBIDDEN = List.of("net.minecraft.client", "net.fabricmc", "net.neoforged", "net.minecraftforge",
            "com.mojang.blaze3d");

    @Test
    void effectPackageImportsNoClientOrLoaderClasses() throws IOException {
        Path dir = Path.of("src/main/java/moriz/orangesunshine/effect");
        List<Path> files;
        // Final review D M-4: walk the subpackages too (effect/legacy).
        try (Stream<Path> stream = Files.walk(dir)) {
            files = stream.filter(p -> p.toString().endsWith(".java")).toList();
        }
        assertTrue(files.size() >= 9, "effect sources not found in " + dir.toAbsolutePath());
        for (Path file : files) {
            String text = Files.readString(file);
            for (String forbidden : FORBIDDEN) {
                assertFalse(text.contains(forbidden), file.getFileName() + " references " + forbidden);
            }
        }
    }
}
