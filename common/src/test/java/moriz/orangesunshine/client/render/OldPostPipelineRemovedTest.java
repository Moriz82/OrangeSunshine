package moriz.orangesunshine.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Plan 4 Task 7 removed the PostChain pipeline (ShaderLoader, PostEffectRenderer and their JSON chains and programs).
 * The R2 backend draws every screen pass, so the old shader assets and classes must not come back.
 */
class OldPostPipelineRemovedTest {
    private static final Path SHADERS = Path.of("src/main/resources/assets/orangesunshine/shaders");
    private static final Path SOURCES = Path.of("src/main/java/moriz/orangesunshine");

    private static List<String> names(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void postFolderHoldsOnlyTheSevenWrappers() throws IOException {
        assertEquals(List.of("os_after.fsh", "os_blur.fsh", "os_composite.fsh", "os_composite_reduced.fsh",
                "os_downsample.fsh", "os_temporal.fsh", "os_warp.fsh", "os_warp.vsh"), names(SHADERS.resolve("post")));
    }

    @Test
    void programGeometryAndOldIncludesAreGone() throws IOException {
        assertEquals(List.of(), names(SHADERS.resolve("program")));
        assertEquals(List.of(), names(SHADERS.resolve("geometry")));
        // Only the fx/ library of the R2 passes stays in include/.
        assertEquals(List.of("fx"), names(SHADERS.resolve("include")));
    }

    @Test
    void oldPipelineClassesAreGone() {
        for (String file : new String[] {"client/render/shader", "client/render/GLStateProxy.java",
                "mixin/client/AccessorPostChain.java", "mixin/client/AccessorPostPass.java"}) {
            assertFalse(Files.exists(SOURCES.resolve(file)), file);
        }
    }
}
