package moriz.orangesunshine.neoforge.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import moriz.orangesunshine.client.clienttest.ScenePins;
import net.minecraft.world.entity.LivingEntity;

/** Holds the swing progress at {@link ScenePins#swing}, so a shot shows a fixed point of a swing. The clienttest source set never reaches the release jar. */
@Mixin(LivingEntity.class)
abstract class SwingPinMixin {
    @Inject(method = "getAttackAnim", at = @At("HEAD"), cancellable = true)
    private void orangesunshine$pinSwing(float partialTick, CallbackInfoReturnable<Float> cir) {
        float swing = ScenePins.swing;
        if (!Float.isNaN(swing)) {
            cir.setReturnValue(swing);
        }
    }
}
