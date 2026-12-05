package moriz.orangesunshine.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import net.minecraft.client.model.geom.ModelLayerLocation;
import org.junit.jupiter.api.Test;

/**
 * The juniper boat model layers. The client render does not run in the test suites, so this checks
 * what the vanilla {@code BoatRenderer} needs: it bakes the registered layer it is given, and it
 * reads its texture from the layer id ({@code textures/entity/<path>.png}).
 */
class BoatModelLayerTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/orangesunshine");
    /** The texture sizes of the vanilla {@code BoatModel.createBoatModel} and {@code createChestBoatModel} meshes. */
    private static final Map<String, List<Integer>> TEXTURE_SIZES = Map.of(
            "boat/juniper", List.of(128, 64),
            "chest_boat/juniper", List.of(128, 128));

    @Test
    void everyBoatLayerIsRegisteredWithATextureOfTheMeshSize() throws IOException {
        List<ModelLayerLocation> registered = PSRenderers.modelLayers().stream().map(PSRenderers.ModelLayerEntry::layer).toList();
        assertEquals(List.of(PSRenderers.JUNIPER_BOAT_LAYER, PSRenderers.JUNIPER_CHEST_BOAT_LAYER), registered,
                "the model layers that the boat renderers bake are registered");
        for (ModelLayerLocation layer : registered) {
            assertEquals("orangesunshine", layer.model().getNamespace(), "namespace of " + layer);
            assertEquals("main", layer.layer(), "layer name of " + layer);
            String path = layer.model().getPath();
            Path texture = ASSETS.resolve("textures/entity/" + path + ".png");
            assertTrue(Files.isRegularFile(texture), "BoatRenderer reads " + texture + " for " + layer);
            BufferedImage image = ImageIO.read(texture.toFile());
            assertEquals(TEXTURE_SIZES.get(path), List.of(image.getWidth(), image.getHeight()), "size of " + texture);
        }
    }
}
