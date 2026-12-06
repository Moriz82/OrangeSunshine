package moriz.orangesunshine.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The model and render changes that art batches 2 and 3 requested (RC-26, RC-27), checked
 * without Minecraft from the source tree. The client suites confirm them in game. The working
 * directory of the test task is {@code common/}.
 */
class ArtBatchModelTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/orangesunshine");
    private static final Path RENDERERS = Path.of("src/main/java/moriz/orangesunshine/client/render/PSRenderers.java");
    private static final Path PEYOTE_MODEL = Path.of("src/main/java/moriz/orangesunshine/client/render/blocks/PeyoteModel.java");
    private static final Path FLUIDS = Path.of("src/main/java/moriz/orangesunshine/fluid/PSFluids.java");

    /** RC-26 item 3 (batch 2 change 3): the lower coffea block shows {@code coffea_stage<age>} at each of its 8 ages. */
    @Test
    void coffeaBottomShowsEveryStage() {
        JsonObject variants = read(ASSETS.resolve("blockstates/coffea.json")).getAsJsonObject("variants");
        Map<String, String> wrong = new TreeMap<>();
        for (int age = 0; age <= 7; age++) {
            String variant = "age=" + age + ",top=false";
            String model = variants.getAsJsonObject(variant).get("model").getAsString();
            if (!model.equals("orangesunshine:block/coffea_stage" + age)) {
                wrong.put(variant, model);
            }
        }
        assertEquals(Map.of(), wrong, "coffea variants that do not show their own stage");
    }

    /** RC-26 item 1 (batch 2 change 1): San Pedro uses its own column models, not the peyote ones. */
    @Test
    void sanPedroUsesItsOwnModels() {
        String text = read(ASSETS.resolve("blockstates/san_pedro_plant.json")).toString();
        assertFalse(text.contains("peyote"), "san_pedro_plant.json names a peyote model");
        assertTrue(text.contains("orangesunshine:block/san_pedro_plant_stage0"), "san_pedro_plant.json uses san_pedro_plant_stage0");
    }

    /**
     * RC-26 item 5 (batch 2 change 5): the cutout plants draw in the cutout layer, and the peyote
     * block entity model uses the entity cutout render type. Without that, transparent pixels
     * render opaque.
     */
    @Test
    void cutoutPlantsUseTheCutoutLayer() throws IOException {
        String renderers = Files.readString(RENDERERS);
        String cutout = cutoutList(renderers);
        for (String block : new String[] {"SAN_PEDRO_BLOCK", "CUT_POPPY_BLOCK", "AYAHUASCA"}) {
            assertTrue(cutout.contains("PSBlocks." + block + ","), block + " is in the cutout layer list");
        }
        assertTrue(Files.readString(PEYOTE_MODEL).contains("RenderTypes::entityCutout"), "PeyoteModel renders with entityCutout");
    }

    /** RC-27 item 2 (batch 3 change 2): the mixing table beaker panes draw translucent. */
    @Test
    void mixingTableIsTranslucent() throws IOException {
        assertTrue(Files.readString(RENDERERS).contains("layers.put(PSBlocks.MIXING_TABLE, ChunkSectionLayer.TRANSLUCENT);"),
                "PSRenderers puts MIXING_TABLE in the translucent layer");
    }

    /**
     * RC-27 item 6 (batch 3 change 6): no fluid keeps the shared orange tint {@code feaa08} or
     * {@code ffaa08}, so red grapes, tomato and the grain mashes show their own colour in the world.
     */
    @Test
    void noFluidHasTheSharedOrangeTint() throws IOException {
        Matcher matcher = Pattern.compile("(?i)\\.color\\(0x[0-9a-f]{2}(feaa08|ffaa08)\\)").matcher(Files.readString(FLUIDS));
        StringBuilder found = new StringBuilder();
        while (matcher.find()) {
            found.append(matcher.group()).append(' ');
        }
        assertEquals("", found.toString().trim(), "fluids with the shared orange tint");
    }

    /** The block list that {@code blockRenderLayers()} puts into the cutout layer. */
    private static String cutoutList(String renderers) {
        int start = renderers.indexOf("List.of(", renderers.indexOf("blockRenderLayers()"));
        int end = renderers.indexOf("ChunkSectionLayer.CUTOUT", start);
        assertTrue(start > 0 && end > start, "PSRenderers.blockRenderLayers() has a cutout list");
        return renderers.substring(start, end);
    }

    private static JsonObject read(Path path) {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
