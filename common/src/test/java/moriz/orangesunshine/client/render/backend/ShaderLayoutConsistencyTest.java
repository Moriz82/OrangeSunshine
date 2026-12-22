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

    /** The fx helpers whose bodies Task 8 wires (Task 5 review minor: a call-arity check per wired helper). */
    private static final List<String> WIRED_HELPERS = List.of("world", "visual_drifting", "heat", "double_vision",
            "symmetry", "cells", "twist", "depth_warp", "lens");
    private static final Pattern DECLARATION = Pattern.compile(
            "^(?:float|int|vec2|vec3|vec4|bool)\\s+(fx_\\w+)\\s*\\(", Pattern.MULTILINE);

    /** The number of top-level comma-separated arguments between the parenthesis at {@code open} and its match. */
    static int arity(String src, int open) {
        int depth = 0;
        int commas = 0;
        boolean any = false;
        for (int i = open; i < src.length(); i++) {
            char ch = src.charAt(i);
            if (ch == '(') {
                depth++;
            } else if (ch == ')') {
                depth--;
                if (depth == 0) {
                    return any ? commas + 1 : 0;
                }
            } else if (ch == ',' && depth == 1) {
                commas++;
            } else if (depth >= 1 && !Character.isWhitespace(ch)) {
                any = true;
            }
        }
        throw new IllegalStateException("unbalanced parenthesis at " + open);
    }

    @Test
    void arityCheckCountsTopLevelArguments() {
        assertEquals(3, arity("f(a, g(b, c), vec2(d, e))", 1));
        assertEquals(0, arity("f( )", 1));
        assertEquals(1, arity("f(x)", 1));
    }

    /** Every wrapper call of a wired fx helper passes exactly the parameters the body declares. */
    @Test
    void wrapperCallsMatchTheWiredHelperSignatures() throws IOException {
        Map<String, Integer> params = new java.util.HashMap<>();
        for (String helper : WIRED_HELPERS) {
            String body = read("include/fx/" + helper + ".glsl");
            Matcher m = DECLARATION.matcher(body);
            while (m.find()) {
                params.put(m.group(1), arity(body, m.end() - 1));
            }
        }
        assertTrue(params.containsKey("fx_symmetry") && params.containsKey("fx_world_pos"), "declarations parsed: " + params.keySet());
        int calls = 0;
        for (String pass : PASSES) {
            String src = read("post/" + pass + ".fsh");
            Matcher call = Pattern.compile("\\b(fx_\\w+)\\s*\\(").matcher(src);
            while (call.find()) {
                Integer expected = params.get(call.group(1));
                if (expected == null) {
                    continue;
                }
                calls++;
                assertEquals(expected, arity(src, call.end() - 1), pass + " call of " + call.group(1) + " at " + call.start());
            }
        }
        assertTrue(calls >= 20, "wrapper calls of the wired helpers found: " + calls);
    }

    @Test
    void wrappersDeclareTheSectionThreeSamplers() throws IOException {
        // Library section 3: InSampler, SceneSampler, DepthSampler, HandDepthSampler, NoiseSampler, FlowSampler, BlurSampler,
        // AfterSampler, HistorySampler. BitsSampler is gone with the digital look.
        Map<String, List<String>> expected = Map.of(
                "os_warp", List.of("InSampler", "SceneSampler", "DepthSampler", "HandDepthSampler", "NoiseSampler", "FlowSampler"),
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
