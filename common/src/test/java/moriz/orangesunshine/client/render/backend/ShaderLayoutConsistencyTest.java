package moriz.orangesunshine.client.render.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import moriz.orangesunshine.client.render.backend.GlslBlockParser.Std140Block;
import org.junit.jupiter.api.Test;

/** The R2 wrapper shaders declare the std140 blocks of {@link UberLayout}, field for field (library section 3). */
class ShaderLayoutConsistencyTest {
    private static final String ROOT = "/assets/orangesunshine/shaders/";
    private static final List<String> PASSES = List.of(
            "os_warp", "os_composite", "os_composite_reduced", "os_temporal", "os_downsample", "os_blur", "os_after");
    /** The blocks each wrapper declares, in order. */
    private static final Map<String, List<String>> BLOCKS = Map.of(
            "os_warp", List.of("OsView", "OsWarp"),
            "os_composite", List.of("OsView", "OsComposite"),
            "os_composite_reduced", List.of("OsWarp", "OsComposite", "OsTemporal"),
            "os_temporal", List.of("OsTemporal"),
            "os_downsample", List.of("OsLowRes"),
            "os_blur", List.of("OsLowRes"),
            "os_after", List.of("OsLowRes"));
    /** Every field is a float except these (std140: vec4 TintColor, mat4 matrices, vec3 CameraPosFrac). */
    private static final Map<String, String> NON_FLOAT = Map.of(
            "TintColor", "vec4", "ViewProj", "mat4", "InvViewProj", "mat4", "CameraPosFrac", "vec3");

    static String read(String relative) throws IOException {
        try (InputStream in = ShaderLayoutConsistencyTest.class.getResourceAsStream(ROOT + relative)) {
            assertNotNull(in, "missing resource " + ROOT + relative);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void wrapperBlocksMatchUberLayout() throws IOException {
        for (String pass : PASSES) {
            List<Std140Block> blocks = GlslBlockParser.parseAll(read("post/" + pass + ".fsh"));
            assertEquals(BLOCKS.get(pass), blocks.stream().map(Std140Block::name).toList(), pass + " block list");
            for (Std140Block b : blocks) {
                assertEquals(UberLayout.fieldsOf(b.name()), b.fieldsInOrder(), pass + " " + b.name());
                for (int i = 0; i < b.fieldsInOrder().size(); i++) {
                    String name = b.fieldsInOrder().get(i);
                    assertEquals(NON_FLOAT.getOrDefault(name, "float"), b.typesInOrder().get(i), pass + " " + name);
                }
            }
        }
    }

    @Test
    void viewBlockIsInFlowAndCompositePasses() throws IOException {
        for (String pass : List.of("os_warp", "os_composite")) {
            List<String> names = GlslBlockParser.parseAll(read("post/" + pass + ".fsh")).stream()
                    .map(Std140Block::name).toList();
            assertTrue(names.contains("OsView"), pass + " declares OsView");
        }
        List<String> reduced = GlslBlockParser.parseAll(read("post/os_composite_reduced.fsh")).stream()
                .map(Std140Block::name).toList();
        assertEquals(List.of("OsWarp", "OsComposite", "OsTemporal"), reduced);
        assertFalse(reduced.contains("OsView"));
    }

    @Test
    void wrappersAreVersion330AndImportExistingFxFiles() throws IOException {
        Pattern imp = Pattern.compile("^#moj_import <orangesunshine:(fx/[a-z_]+\\.glsl)>\\s*$", Pattern.MULTILINE);
        for (String pass : PASSES) {
            String src = read("post/" + pass + ".fsh");
            assertTrue(src.startsWith("#version 330"), pass + " starts with #version 330");
            assertTrue(src.contains("in vec2 texCoord;"), pass + " has texCoord");
            assertTrue(src.contains("out vec4 fragColor;"), pass + " has fragColor");
            Matcher m = imp.matcher(src);
            int count = 0;
            while (m.find()) {
                count++;
                read("include/" + m.group(1)); // fails if the include does not exist
            }
            assertTrue(count > 0, pass + " imports at least one fx file");
        }
    }

    @Test
    void wrappersDeclareTheSectionThreeSamplers() throws IOException {
        // Library section 3: InSampler, DepthSampler, HandDepthSampler, NoiseSampler, FlowSampler, BlurSampler,
        // AfterSampler, HistorySampler. BitsSampler is gone with the digital look.
        Map<String, List<String>> expected = Map.of(
                "os_warp", List.of("InSampler", "DepthSampler", "HandDepthSampler", "NoiseSampler", "FlowSampler"),
                "os_composite", List.of("InSampler", "DepthSampler", "HandDepthSampler", "BlurSampler", "AfterSampler"),
                // The reduced pass reads no noise texture (Task 5 review), so it declares no NoiseSampler.
                "os_composite_reduced", List.of("InSampler", "FlowSampler"),
                "os_temporal", List.of("InSampler", "HistorySampler"),
                "os_downsample", List.of("InSampler"),
                "os_blur", List.of("InSampler"),
                "os_after", List.of("InSampler", "BlurSampler", "AfterSampler"));
        for (Map.Entry<String, List<String>> e : expected.entrySet()) {
            String src = read("post/" + e.getKey() + ".fsh");
            for (String sampler : e.getValue()) {
                assertTrue(src.contains("uniform sampler2D " + sampler + ";"), e.getKey() + " declares " + sampler);
            }
            assertFalse(src.contains("BitsSampler"), e.getKey());
        }
        assertFalse(read("post/os_composite_reduced.fsh").contains("NoiseSampler"), "os_composite_reduced");
    }
}
