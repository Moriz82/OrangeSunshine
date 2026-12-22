package moriz.orangesunshine.neoforge.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import moriz.orangesunshine.client.clienttest.ScenePins;
import moriz.orangesunshine.client.render.backend.r2.R2Targets;

/** Keeps the depth snapshot of an earlier frame while {@link ScenePins#keepDepth} is set. The clienttest source set never reaches the release jar. */
@Mixin(R2Targets.class)
abstract class DepthPinMixin {
    @Inject(method = "snapshotDepth", at = @At("HEAD"), cancellable = true)
    private void orangesunshine$keepDepth(CallbackInfo ci) {
        if (ScenePins.keepDepth) {
            ci.cancel();
        }
    }
}
