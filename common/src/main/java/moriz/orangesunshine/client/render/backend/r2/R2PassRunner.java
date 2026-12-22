package moriz.orangesunshine.client.render.backend.r2;

import java.util.OptionalInt;
import java.util.function.Supplier;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.RenderStats;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Runs the screen passes of one frame in the library section 2 order: F1 warp, the quarter-resolution chain L1 to
 * L3 (and L4 for after images), F2 composite, F3 temporal and the history copy. The first full-resolution pass reads
 * the main target, the last one writes it, and the passes between ping-pong through W and C. With one
 * full-resolution pass the main target is copied to W first. Every pipeline-declared sampler and block is bound on
 * every draw (the GL backend validates both in a dev client), with stale contents where the plan does not use them.
 * Labels, samplers and buffer slices are created once, so a frame does not allocate.
 */
final class R2PassRunner {
    private static final Supplier<String> WARP_LABEL = () -> "orangesunshine F1 os_warp";
    private static final Supplier<String> DOWNSAMPLE_LABEL = () -> "orangesunshine L1 os_downsample";
    private static final Supplier<String> BLUR_H_LABEL = () -> "orangesunshine L2 os_blur";
    private static final Supplier<String> BLUR_V_LABEL = () -> "orangesunshine L3 os_blur";
    private static final Supplier<String> AFTER_LABEL = () -> "orangesunshine L4 os_after";
    private static final Supplier<String> COMPOSITE_LABEL = () -> "orangesunshine F2 os_composite";
    private static final Supplier<String> REDUCED_LABEL = () -> "orangesunshine os_composite_reduced";
    private static final Supplier<String> TEMPORAL_LABEL = () -> "orangesunshine F3 os_temporal";

    static final Identifier NOISE = OrangeSunshine.id("textures/effect/heat_distortion_noise.png");
    static final Identifier FLOW = OrangeSunshine.id("textures/effect/flow.png");

    private GpuSampler linear;
    private GpuSampler nearest;
    private GpuSampler repeat;

    /** The full-resolution view the next pass reads. */
    private GpuTextureView current;
    private int fullDone;

    private void ensureSamplers() {
        if (linear == null) {
            linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            repeat = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        }
    }

    void run(CommandEncoder encoder, RenderTarget main, PassPlan plan, R2Targets targets, R2Uniforms uniforms, RenderStats stats) {
        ensureSamplers();
        int mask = plan.mask();
        int fullPasses = plan.fullResPasses();
        GpuTextureView mainColor = main.getColorTextureView();
        GpuTextureView handDepth = main.getDepthTextureView();
        // Before any pass opens: the first lookup of a resource texture uploads it, and no command may run while a
        // render pass is open.
        GpuTextureView noise = texture(NOISE);
        GpuTextureView flow = texture(FLOW);
        fullDone = 0;
        current = mainColor;
        if (plan.copyMainFirst()) {
            encoder.copyTextureToTexture(main.getColorTexture(), targets.w(), 0, 0, 0, 0, 0, targets.width(), targets.height());
            stats.copies++;
            current = targets.wView();
        }
        if ((mask & PassPlan.REDUCED) != 0) {
            GpuTextureView in = current;
            try (RenderPass pass = full(encoder, REDUCED_LABEL, mainColor, targets, fullPasses, R2Pipelines.COMPOSITE_REDUCED, stats)) {
                pass.bindTexture("InSampler", in, linear);
                pass.bindTexture("FlowSampler", flow, repeat);
                pass.setUniform("OsWarp", uniforms.warp());
                pass.setUniform("OsComposite", uniforms.composite());
                pass.setUniform("OsTemporal", uniforms.temporal());
                pass.draw(0, 3);
            }
            return;
        }
        if ((mask & PassPlan.WARP) != 0) {
            GpuTextureView in = current;
            try (RenderPass pass = full(encoder, WARP_LABEL, mainColor, targets, fullPasses, R2Pipelines.WARP, stats)) {
                pass.bindTexture("InSampler", in, linear);
                pass.bindTexture("SceneSampler", targets.sceneSnapView(), linear);
                pass.bindTexture("DepthSampler", targets.depthSnapView(), nearest);
                pass.bindTexture("HandDepthSampler", handDepth, nearest);
                pass.bindTexture("NoiseSampler", noise, repeat);
                pass.bindTexture("FlowSampler", flow, repeat);
                pass.setUniform("OsView", uniforms.view());
                pass.setUniform("OsWarp", uniforms.warp());
                pass.draw(0, 3);
            }
        }
        if ((mask & PassPlan.LOWRES) != 0) {
            lowRes(encoder, DOWNSAMPLE_LABEL, targets.qaView(), R2Pipelines.DOWNSAMPLE, current, uniforms, true, stats);
            lowRes(encoder, BLUR_H_LABEL, targets.qbView(), R2Pipelines.BLUR, targets.qaView(), uniforms, true, stats);
            lowRes(encoder, BLUR_V_LABEL, targets.qaView(), R2Pipelines.BLUR, targets.qbView(), uniforms, false, stats);
            if ((mask & PassPlan.AFTER) != 0) {
                try (RenderPass pass = encoder.createRenderPass(AFTER_LABEL, targets.afterNext(), OptionalInt.empty())) {
                    stats.lowResPasses++;
                    pass.setPipeline(R2Pipelines.AFTER);
                    pass.bindTexture("InSampler", current, linear);
                    pass.bindTexture("BlurSampler", targets.qaView(), linear);
                    pass.bindTexture("AfterSampler", targets.afterLatest(), linear);
                    pass.setUniform("OsLowRes", uniforms.lowResH());
                    pass.draw(0, 3);
                }
                targets.swapAfter();
            }
        }
        if ((mask & PassPlan.COMPOSITE) != 0) {
            GpuTextureView in = current;
            try (RenderPass pass = full(encoder, COMPOSITE_LABEL, mainColor, targets, fullPasses, R2Pipelines.COMPOSITE, stats)) {
                pass.bindTexture("InSampler", in, linear);
                pass.bindTexture("DepthSampler", targets.depthSnapView(), nearest);
                pass.bindTexture("HandDepthSampler", handDepth, nearest);
                pass.bindTexture("BlurSampler", targets.qaView(), linear);
                pass.bindTexture("AfterSampler", targets.afterLatest(), linear);
                pass.setUniform("OsView", uniforms.view());
                pass.setUniform("OsComposite", uniforms.composite());
                pass.draw(0, 3);
            }
        }
        if ((mask & PassPlan.TEMPORAL) != 0) {
            GpuTextureView in = current;
            try (RenderPass pass = full(encoder, TEMPORAL_LABEL, mainColor, targets, fullPasses, R2Pipelines.TEMPORAL, stats)) {
                pass.bindTexture("InSampler", in, linear);
                pass.bindTexture("HistorySampler", targets.historyView(), linear);
                pass.setUniform("OsTemporal", uniforms.temporal());
                pass.draw(0, 3);
            }
            encoder.copyTextureToTexture(main.getColorTexture(), targets.history(), 0, 0, 0, 0, 0, targets.width(), targets.height());
            stats.copies++;
        }
    }

    /**
     * Opens the next full-resolution pass: the last one writes the main target, the others W and C in turn. The pass
     * output becomes {@link #current} for the next pass.
     */
    private RenderPass full(CommandEncoder encoder, Supplier<String> label, GpuTextureView mainColor, R2Targets targets,
            int fullPasses, RenderPipeline pipeline, RenderStats stats) {
        GpuTextureView out;
        if (fullDone == fullPasses - 1) {
            out = mainColor;
        } else {
            out = fullDone % 2 == 0 ? targets.wView() : targets.cView();
        }
        fullDone++;
        RenderPass pass = encoder.createRenderPass(label, out, OptionalInt.empty());
        stats.passes++;
        pass.setPipeline(pipeline);
        current = out;
        return pass;
    }

    private void lowRes(CommandEncoder encoder, Supplier<String> label, GpuTextureView out, RenderPipeline pipeline,
            GpuTextureView in, R2Uniforms uniforms, boolean horizontal, RenderStats stats) {
        try (RenderPass pass = encoder.createRenderPass(label, out, OptionalInt.empty())) {
            stats.lowResPasses++;
            pass.setPipeline(pipeline);
            pass.bindTexture("InSampler", in, linear);
            pass.setUniform("OsLowRes", horizontal ? uniforms.lowResH() : uniforms.lowResV());
            pass.draw(0, 3);
        }
    }

    /**
     * The texture view of a resource texture. Looked up per frame (a map lookup): a resource reload replaces the GPU
     * texture. The first lookup loads and uploads it, so it must not run inside a render pass.
     */
    private static GpuTextureView texture(Identifier id) {
        return Minecraft.getInstance().getTextureManager().getTexture(id).getTextureView();
    }
}
