package moriz.orangesunshine.neoforge.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import moriz.orangesunshine.client.clienttest.LightPin;
import net.minecraft.client.renderer.LightTexture;

/**
 * Holds the block-light red flicker at 0 while {@link LightPin#pinned} is set, so the effect shots of a scene with
 * block light do not depend on the random flicker step of each client tick (controller finding C1). It belongs to the
 * dev-only mod {@code orangesunshine_test} of the clienttest source set, which never reaches the release jar.
 */
@Mixin(LightTexture.class)
abstract class LightFlickerMixin {
    @Shadow
    private float blockLightRedFlicker;

    @Inject(method = "tick", at = @At("TAIL"))
    private void orangesunshine$pinFlicker(CallbackInfo ci) {
        if (LightPin.pinned) {
            blockLightRedFlicker = 0f;
        }
    }
}
