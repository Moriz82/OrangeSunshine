package moriz.orangesunshine.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import moriz.orangesunshine.block.ErgotDrop;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/** Adds the ergot drop of mature wheat and rye to the block drops ({@link ErgotDrop}). */
@Mixin(BlockBehaviour.class)
abstract class MixinBlockBehaviour {
    @Inject(method = "getDrops", at = @At("RETURN"), cancellable = true)
    private void orangesunshine$addErgot(BlockState state, LootParams.Builder params, CallbackInfoReturnable<List<ItemStack>> info) {
        info.setReturnValue(ErgotDrop.addTo(state, params.getLevel(), info.getReturnValue()));
    }
}
