package moriz.orangesunshine.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import moriz.orangesunshine.client.effect.ClientEffects;
import moriz.orangesunshine.client.render.DrugRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class MixinGameRenderer {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private Camera mainCamera;

    @Shadow
    public abstract float getDepthFar();

    /** Builds the per-frame {@code EffectFrame} and its pass plan before anything in the frame reads them. */
    @Inject(method = "render", at = @At("HEAD"), require = 1)
    private void orangesunshine$beginEffectFrame(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        ClientEffects.beginFrame(this.minecraft, deltaTracker);
    }

    /**
     * Inject into the private bobHurt camera-shake method so that drug-induced
     * screen distortion (camera drift, wobble, translation) is applied together
     * with the vanilla hurt-bob transform.  Using TAIL so vanilla transform
     * runs first and drug effects are layered on top.
     */
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void onBobHurt(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        DrugRenderer.INSTANCE.distortScreen(poseStack, partialTick);
    }

    /**
     * The snapshot of the depth and the colour of the level without the hand (library section 4.2). Anchor, checked against 1.21.11 (Mojang mappings, NeoForge 21.11.48
     * sources): {@code GameRenderer.renderLevel} has one {@code CommandEncoder.clearDepthTexture} call, right after
     * {@code LevelRenderer.renderLevel} and right before {@code renderItemInHand}, so the main depth still holds the
     * level here and holds only the hand at post time. The frame graph of the level has run by then, with the Fabulous
     * transparency chain in it, so the main colour is complete. Locals: {@code Matrix4f} ordinal 0 is the projection after
     * {@code bobHurt}, {@code bobView} and the nausea warp (the matrix the level was drawn with), and the one
     * {@code Quaternionf} is {@code mainCamera.rotation().conjugate()}, the view rotation of {@code matrix4f1}.
     * NeoForge adds only a {@code RenderLevelStageEvent} post in this method and no {@code Matrix4f} local.
     */
    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"),
            require = 1,
            allow = 1)
    private void orangesunshine$captureDepth(DeltaTracker deltaTracker, CallbackInfo ci,
            @Local(ordinal = 0) Matrix4f projection, @Local Quaternionf viewRotation) {
        ClientEffects.captureView(projection, viewRotation, this.mainCamera.position(), this.getDepthFar());
        ClientEffects.captureDepth();
    }

    /**
     * The screen passes, once per frame. Anchor, checked against 1.21.11: the first
     * {@code CommandEncoder.clearDepthTexture} call in {@code GameRenderer.render} comes after {@code renderLevel}
     * and the vanilla post chain and before the GUI. Running at {@code TAIL} or from
     * {@link net.minecraft.client.gui.Gui} caused double application and/or GPU desync (black screen).
     */
    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V",
                    shift = At.Shift.BEFORE,
                    ordinal = 0))
    private void orangesunshine$renderPost(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        ClientEffects.renderPost();
    }
}
