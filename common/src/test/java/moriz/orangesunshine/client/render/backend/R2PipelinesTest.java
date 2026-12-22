package moriz.orangesunshine.client.render.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import moriz.orangesunshine.client.render.backend.GlslBlockParser.Std140Block;
import moriz.orangesunshine.client.render.backend.r2.R2Pipelines;
import org.junit.jupiter.api.Test;

/**
 * The seven R2 pipelines declare exactly the samplers and std140 blocks their wrapper shader reads. In a dev client
 * the GL backend validates every draw: a block the pipeline names but the pass does not bind fails with "Missing
 * uniform", and a sampler the shader uses but the pipeline does not name is never bound.
 */
class R2PipelinesTest {
    private static final Pattern SAMPLER = Pattern.compile("^uniform sampler2D (\\w+);", Pattern.MULTILINE);

    @Test
    void sevenPipelines() {
        assertEquals(7, R2Pipelines.ALL.size());
        assertEquals(List.of(R2Pipelines.WARP, R2Pipelines.COMPOSITE, R2Pipelines.COMPOSITE_REDUCED, R2Pipelines.TEMPORAL,
                R2Pipelines.DOWNSAMPLE, R2Pipelines.BLUR, R2Pipelines.AFTER), R2Pipelines.ALL);
    }

    @Test
    void pipelinesMatchTheirShaders() throws IOException {
        for (RenderPipeline pipeline : R2Pipelines.ALL) {
            String name = pipeline.getFragmentShader().getPath();
            assertEquals("orangesunshine", pipeline.getFragmentShader().getNamespace(), name);
            assertEquals(pipeline == R2Pipelines.WARP ? "orangesunshine:post/os_warp" : "minecraft:core/screenquad",
                    pipeline.getVertexShader().toString(), name);
            assertEquals("orangesunshine:pipeline/" + name.substring("post/".length()), pipeline.getLocation().toString());
            String source = ShaderLayoutConsistencyTest.read(name + ".fsh");
            List<String> samplers = new ArrayList<>();
            Matcher m = SAMPLER.matcher(source);
            while (m.find()) {
                samplers.add(m.group(1));
            }
            assertEquals(samplers, pipeline.getSamplers(), name + " samplers");
            List<String> blocks = GlslBlockParser.parseAll(source).stream().map(Std140Block::name).toList();
            List<String> uniforms = new ArrayList<>();
            for (RenderPipeline.UniformDescription u : pipeline.getUniforms()) {
                assertEquals(UniformType.UNIFORM_BUFFER, u.type(), name + " " + u.name());
                uniforms.add(u.name());
            }
            assertEquals(blocks, uniforms, name + " blocks");
        }
    }

    /** The vertex stage of the warp pass reads only samplers the pipeline names and hands every outline over. */
    @Test
    void warpVertexShaderMatchesTheFragmentShader() throws IOException {
        String vertex = ShaderLayoutConsistencyTest.read("post/os_warp.vsh");
        String fragment = ShaderLayoutConsistencyTest.read("post/os_warp.fsh");
        Matcher sampler = SAMPLER.matcher(vertex);
        assertTrue(sampler.find());
        assertEquals("HandDepthSampler", sampler.group(1));
        assertFalse(sampler.find());
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("^((?:flat )?)out (vec\\d \\w+;)", Pattern.MULTILINE).matcher(vertex);
        while (m.find()) {
            out.add(m.group(1) + "in " + m.group(2));
        }
        assertEquals(5, out.size());
        for (String input : out) {
            assertTrue(fragment.contains("\n" + input), input);
        }
    }

    @Test
    void validCountIsZeroBeforeTheFirstWarmUp() {
        assertEquals(0, R2Pipelines.validCount());
    }
}
