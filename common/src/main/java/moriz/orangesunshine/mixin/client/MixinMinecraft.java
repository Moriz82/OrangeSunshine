package moriz.orangesunshine.mixin.client;

import moriz.orangesunshine.client.effect.ClientEffects;
import moriz.orangesunshine.client.effect.SubstanceClientSource;
import moriz.orangesunshine.client.render.DrugRenderer;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MixinMinecraft {
    @Inject(method = "tick", at = @At("RETURN"))
    private void onTick(CallbackInfo info) {
        Minecraft mc = (Minecraft) (Object) this;
        SubstanceClientSource.tick(mc.player);
        if (mc.player != null) {
            DrugProperties.of((Entity) mc.player).ifPresent(properties -> {
                DrugRenderer.INSTANCE.update(properties, mc.player);
            });
        }
        // Releases the render targets after a stretch of ticks without a screen pass.
        ClientEffects.onClientTick();
    }

    /**
     * Every client disconnect (leaving a world or server, a kick, a lost connection, a transfer) ends
     * here. The next server sends its own substance definitions, so the client forgets this one's.
     */
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("RETURN"))
    private void onDisconnect(CallbackInfo info) {
        SubstanceManager.resetClient();
    }
}
