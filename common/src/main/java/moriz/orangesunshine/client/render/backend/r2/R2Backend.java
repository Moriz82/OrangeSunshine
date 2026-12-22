package moriz.orangesunshine.client.render.backend.r2;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.render.backend.DrugRenderBackend;
import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.QualityMode;
import moriz.orangesunshine.client.render.backend.RenderStats;
import moriz.orangesunshine.client.render.backend.UniformPacker;
import moriz.orangesunshine.client.render.backend.UniformTarget;
import net.minecraft.client.Minecraft;

/**
 * The Blaze3D (R2) backend: persistent targets, uniform buffers written once per frame, and at most four screen
 * passes (library section 2). A sober frame does no GPU work: {@link #render} returns at once for an empty plan, and
 * the targets are released after {@link #RELEASE_AFTER_SOBER_TICKS} sober ticks. Render thread only.
 */
public final class R2Backend implements DrugRenderBackend {
    public static final int RELEASE_AFTER_SOBER_TICKS = 200;

    private final R2Targets targets = new R2Targets();
    private final R2Uniforms uniforms = new R2Uniforms();
    private final R2PassRunner runner = new R2PassRunner();
    private final RenderStats stats = new RenderStats();
    private final UniformTarget packed = new UniformTarget();
    private int soberTicks;
    private boolean warmUpFailed;

    public R2Targets targets() {
        return targets;
    }

    /** True after a warm-up with an invalid pipeline. The frame plan uses {@code OFF} until a warm-up succeeds. */
    public boolean warmUpFailed() {
        return warmUpFailed;
    }

    /** Checks the pipelines again without the log line. The next non-sober frame calls it while the warm-up failed. */
    public void retryWarmUp() {
        warmUpFailed = R2Pipelines.recheck(RenderSystem.getDevice()) < R2Pipelines.COUNT;
    }

    /** Creates or resizes the targets to the main target. */
    private RenderTarget ensureTargets() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        targets.ensure(main.width, main.height);
        stats.targetsAlive = true;
        return main;
    }

    @Override
    public void captureDepth(EffectFrame frame, PassPlan plan) {
        if ((plan.mask() & PassPlan.DEPTH) == 0) {
            return;
        }
        RenderTarget main = ensureTargets();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        targets.snapshotDepth(encoder, main);
        stats.copies++;
        if ((plan.mask() & PassPlan.WARP) != 0) {
            targets.snapshotScene(encoder, main);
            stats.copies++;
        }
    }

    @Override
    public void render(EffectFrame frame, PassPlan plan) {
        if (plan.isEmpty()) {
            return;
        }
        soberTicks = 0;
        GpuDevice device = RenderSystem.getDevice();
        RenderTarget main = ensureTargets();
        uniforms.ensure(device);
        int mask = plan.mask();
        UniformPacker.pack(frame, (mask & PassPlan.REDUCED) != 0 ? QualityMode.REDUCED : QualityMode.FULL, packed);
        CommandEncoder encoder = device.createCommandEncoder();
        uniforms.upload(encoder, packed, mask, targets.quarterWidth(), targets.quarterHeight(), stats);
        runner.run(encoder, main, plan, targets, uniforms, stats);
    }

    @Override
    public void onResourceReload() {
        R2Pipelines.warmUp(RenderSystem.getDevice());
        warmUpFailed = R2Pipelines.validCount() < R2Pipelines.COUNT;
    }

    @Override
    public void tickSober() {
        if (++soberTicks >= RELEASE_AFTER_SOBER_TICKS && targets.alive()) {
            targets.release();
            uniforms.close();
            stats.targetsAlive = false;
        }
    }

    @Override
    public RenderStats stats() {
        return stats;
    }

    @Override
    public void close() {
        targets.release();
        uniforms.close();
        stats.targetsAlive = false;
    }
}
