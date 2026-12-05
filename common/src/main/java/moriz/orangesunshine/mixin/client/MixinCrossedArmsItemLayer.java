package moriz.orangesunshine.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;

import moriz.orangesunshine.client.render.entity.DrFleurLayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the held trade item of a Dr. Fleur villager. Vanilla draws it at the crossed arms, which
 * Dr. Fleur does not have ({@code MixinVillagerModel} hides them), so it would float in front of
 * the lab coat. Other villagers and the wandering trader keep it.
 */
@Mixin(CrossedArmsItemLayer.class)
abstract class MixinCrossedArmsItemLayer {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HoldingEntityRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void orangesunshine$hideForDrFleur(PoseStack poseStack, SubmitNodeCollector collector, int light,
            HoldingEntityRenderState state, float yRot, float xRot, CallbackInfo info) {
        if (DrFleurLayer.hidesHeldItem(state)) {
            info.cancel();
        }
    }
}
