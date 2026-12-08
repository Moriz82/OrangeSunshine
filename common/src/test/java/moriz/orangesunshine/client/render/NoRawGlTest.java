package moriz.orangesunshine.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Global constraint "No raw GL" (Plan 4): client code on R2 drives the GPU only through Blaze3D ({@code GpuDevice},
 * {@code CommandEncoder}, {@code RenderPass}). It never calls GL state directly.
 */
class NoRawGlTest {
    private static final Path SOURCES = Path.of("src/main/java");
    private static final List<String> FORBIDDEN = List.of("GlStateManager", "org.lwjgl.opengl", "RenderSystem._");

    @Test
    void noRawGlInClientCode() throws IOException {
        List<Path> files;
        try (Stream<Path> stream = Files.walk(SOURCES)) {
            files = stream.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> SOURCES.relativize(p).toString().replace('\\', '/').contains("/client/"))
                    .sorted()
                    .toList();
        }
        assertTrue(files.size() > 100, "the scan found only " + files.size() + " client files under " + SOURCES.toAbsolutePath());
        List<String> problems = new ArrayList<>();
        for (Path file : files) {
            List<String> lines = Files.readAllLines(file);
            for (int i = 0; i < lines.size(); i++) {
                for (String token : FORBIDDEN) {
                    if (lines.get(i).contains(token)) {
                        problems.add(SOURCES.relativize(file) + ":" + (i + 1) + " uses " + token);
                    }
                }
            }
        }
        assertEquals(List.of(), problems);
    }
}
