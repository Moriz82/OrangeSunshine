package moriz.orangesunshine.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Source checks of the mod's block entity renderers. The client render itself does not run in the
 * test suites, so these checks catch the two mistakes that made barrels invisible.
 */
class BlockEntityRendererSourceTest {
    private static final Path BLOCKS = Path.of("src/main/java/moriz/orangesunshine/client/render/blocks");

    /**
     * Renderers that override {@code extractRenderState} without the base extraction, so they draw
     * at the world origin, unlit. The list is exact: the test fails if an entry gets the base
     * extraction or another renderer loses it.
     */
    private static final Set<String> WITHOUT_BASE_EXTRACTION = Set.of(
            "DrinksBlockEntityRenderer.java",
            "FlaskBlockEntityRenderer.java",
            "MashTubBlockEntityRenderer.java",
            "PeyoteBlockEntityRenderer.java",
            "RiftJarBlockEntityRenderer.java");

    /**
     * A renderer that overrides {@code extractRenderState} must call the default method or
     * {@code BlockEntityRenderState.extractBase}. They set the block position, light and break
     * progress of the render state. Without them the block draws at the world origin, unlit.
     */
    @Test
    void extractRenderStateKeepsTheBaseExtraction() throws IOException {
        List<Path> files;
        try (Stream<Path> stream = Files.list(BLOCKS)) {
            files = stream.filter(p -> p.toString().endsWith("Renderer.java")).sorted().toList();
        }
        assertTrue(files.size() >= 9, "block entity renderer sources not found in " + BLOCKS.toAbsolutePath());
        Set<String> without = new TreeSet<>();
        for (Path file : files) {
            String text = Files.readString(file);
            if (text.contains("void extractRenderState(")
                    && !text.contains("BlockEntityRenderer.super.extractRenderState(")
                    && !text.contains("BlockEntityRenderState.extractBase(")) {
                without.add(file.getFileName().toString());
            }
        }
        assertEquals(new TreeSet<>(WITHOUT_BASE_EXTRACTION), without, "renderers without the base extraction");
    }

    /**
     * The renderer poses a model when it draws it ({@code Model.setupAnim}), and the default
     * {@code setupAnim} resets the pose. So the barrel model sets its pose in {@code setupAnim}.
     */
    @Test
    void barrelModelPosesItselfInSetupAnim() throws IOException {
        String text = Files.readString(BLOCKS.resolve("BarrelModel.java"));
        assertTrue(text.contains("extends Model<BarrelRenderState>"), "BarrelModel is a Model<BarrelRenderState>");
        assertTrue(text.contains("public void setupAnim(BarrelRenderState state)"), "BarrelModel overrides setupAnim");
    }
}
