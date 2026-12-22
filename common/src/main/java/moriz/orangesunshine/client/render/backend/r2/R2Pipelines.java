package moriz.orangesunshine.client.render.backend.r2;

import java.util.List;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.GpuDevice;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The seven screen pipelines of the R2 backend (library section 2). Each one draws the vanilla full-screen triangle
 * ({@code core/screenquad}, for the warp pass {@code post/os_warp.vsh}, which also finds the outline of the hand) with a
 * wrapper fragment shader in {@code shaders/post/}, no depth test, no depth write and no blend. Every pipeline names exactly the samplers and std140 blocks its shader reads, in source order
 * ({@code R2PipelinesTest}). {@link #warmUp} compiles them after every resource reload.
 */
public final class R2Pipelines {
    public static final RenderPipeline WARP = pipeline("os_warp",
            Identifier.fromNamespaceAndPath(OrangeSunshine.MOD_ID, "post/os_warp"),
            new String[] {"InSampler", "DepthSampler", "HandDepthSampler", "NoiseSampler", "FlowSampler"}, "OsView", "OsWarp");
    public static final RenderPipeline COMPOSITE = pipeline("os_composite",
            new String[] {"InSampler", "DepthSampler", "HandDepthSampler", "BlurSampler", "AfterSampler"}, "OsView", "OsComposite");
    public static final RenderPipeline COMPOSITE_REDUCED = pipeline("os_composite_reduced",
            new String[] {"InSampler", "FlowSampler"}, "OsWarp", "OsComposite", "OsTemporal");
    public static final RenderPipeline TEMPORAL = pipeline("os_temporal", new String[] {"InSampler", "HistorySampler"}, "OsTemporal");
    public static final RenderPipeline DOWNSAMPLE = pipeline("os_downsample", new String[] {"InSampler"}, "OsLowRes");
    public static final RenderPipeline BLUR = pipeline("os_blur", new String[] {"InSampler"}, "OsLowRes");
    public static final RenderPipeline AFTER = pipeline("os_after", new String[] {"InSampler", "BlurSampler", "AfterSampler"}, "OsLowRes");

    public static final List<RenderPipeline> ALL = List.of(WARP, COMPOSITE, COMPOSITE_REDUCED, TEMPORAL, DOWNSAMPLE, BLUR, AFTER);
    public static final int COUNT = 7;

    private static int validCount;

    private R2Pipelines() {
    }

    static RenderPipeline pipeline(String name, String[] samplers, String... blocks) {
        return pipeline(name, Identifier.withDefaultNamespace("core/screenquad"), samplers, blocks);
    }

    private static RenderPipeline pipeline(String name, Identifier vertexShader, String[] samplers, String... blocks) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(OrangeSunshine.MOD_ID, "pipeline/" + name))
                .withVertexShader(vertexShader)
                .withFragmentShader(Identifier.fromNamespaceAndPath(OrangeSunshine.MOD_ID, "post/" + name));
        for (String sampler : samplers) {
            builder.withSampler(sampler);
        }
        for (String block : blocks) {
            builder.withUniform(block, UniformType.UNIFORM_BUFFER);
        }
        return builder.build();
    }

    /** Valid pipelines after the last {@link #warmUp}, 0 before the first one. */
    public static int validCount() {
        return validCount;
    }

    /**
     * Compiles the seven pipelines (the device caches each one until the next reload clears its cache) and counts the
     * valid ones. The resource reload listener calls it after every reload, also while sober, and logs the count
     * once. GLSL compile and link errors are logged by the device.
     */
    public static void warmUp(GpuDevice device) {
        validCount = count(device);
        OrangeSunshine.LOGGER.info("Orange Sunshine render pipelines: {} of {} valid", validCount, COUNT);
    }

    /** {@link #warmUp} without the log line, for the retry of a failed warm-up. */
    static int recheck(GpuDevice device) {
        validCount = count(device);
        return validCount;
    }

    private static int count(GpuDevice device) {
        int valid = 0;
        for (int i = 0; i < ALL.size(); i++) {
            if (device.precompilePipeline(ALL.get(i)).isValid()) {
                valid++;
            }
        }
        return valid;
    }
}
