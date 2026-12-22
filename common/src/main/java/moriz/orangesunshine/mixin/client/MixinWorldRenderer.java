package moriz.orangesunshine.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import moriz.orangesunshine.client.effect.ClientEffects;
import moriz.orangesunshine.client.render.DrugRenderer;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class MixinWorldRenderer {

    /**
     * Keeps the vanilla block outline out of the depth buffer while the warp pass reads it (ruling P4-R26). The outline is
     * drawn 1/256 nearer to the camera than its block, and the surface terms would take it for an object of its own.
     * {@code linesTranslucent()} is {@code lines()} without the depth write. Checked against 1.21.11: the method calls
     * {@code lines()} once, and the high contrast outline writes no depth. A type that another mod put in place stays.
     * With Fabulous graphics the vanilla type stays too (ruling P4-R27): the outline goes into the item entity target and
     * never into the depth that the warp reads, and {@code transparency.fsh} needs its depth to sort it before a chest.
     */
    @ModifyExpressionValue(
            method = "renderBlockOutline",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;lines()Lnet/minecraft/client/renderer/rendertype/RenderType;"),
            require = 1)
    private RenderType orangesunshine$outlineWithoutDepth(RenderType lines) {
        boolean swap = lines == RenderTypes.LINES && ClientEffects.warpReadsDepth() && !Minecraft.useShaderTransparency();
        return swap ? RenderTypes.linesTranslucent() : lines;
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;execute(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder$Inspector;)V"))
    private void onRenderLevel(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, Matrix4f modelViewMatrix, Matrix4f projectionMatrix, Matrix4f projectionMatrix2, GpuBufferSlice gpuBufferSlice, Vector4f vector4f, boolean bl, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            DrugProperties properties = DrugProperties.of(mc.player);
            if (properties != null && properties.getHallucinations().getHallucinationStrength(deltaTracker.getGameTimeDeltaPartialTick(false)) > 0) {
                // This might be too late as the frame graph is about to execute, but let's try.
                // In a real port, we should add a pass to the FrameGraph.
                // For now, let's just call it and see if it crashes.
                PoseStack matrices = new PoseStack();
                matrices.pushPose();
                matrices.mulPose(modelViewMatrix);
                DrugRenderer.INSTANCE.renderAllHallucinations(matrices, mc.renderBuffers().bufferSource(), camera, deltaTracker.getGameTimeDeltaPartialTick(false), properties);
                matrices.popPose();
            }
        }
    }
}
