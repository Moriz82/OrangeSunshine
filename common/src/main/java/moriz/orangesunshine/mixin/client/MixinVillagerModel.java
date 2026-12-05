package moriz.orangesunshine.mixin.client;

import moriz.orangesunshine.client.render.entity.DrFleurLayer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides every vanilla part of a Dr. Fleur villager (ruling P3-R48): {@code DrFleurLayer} draws
 * the whole villager instead. The base model and the profession layer both draw a
 * {@link VillagerModel}, and the frame sets each one up with the villager's render state just
 * before it draws it, so this decides per villager. Other villagers keep their parts.
 */
@Mixin(VillagerModel.class)
abstract class MixinVillagerModel {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V", at = @At("TAIL"))
    private void orangesunshine$hideForDrFleur(VillagerRenderState state, CallbackInfo info) {
        ((Model<?>) (Object) this).root().visible = !DrFleurLayer.isDrFleur(state.villagerData);
    }
}
