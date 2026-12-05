package moriz.orangesunshine.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import moriz.orangesunshine.block.CutPoppyBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Shears on a vanilla poppy cut it into a cut poppy (L16 mechanic, feature spec section 6). */
@Mixin(ShearsItem.class)
abstract class MixinShearsItem {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void orangesunshine$cutPoppy(UseOnContext context, CallbackInfoReturnable<InteractionResult> info) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!level.getBlockState(pos).is(Blocks.POPPY)) {
            return;
        }
        if (!level.isClientSide()) {
            CutPoppyBlock.cut(level, pos);
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0F, 1.0F);
            Player player = context.getPlayer();
            if (player != null) {
                context.getItemInHand().hurtAndBreak(1, player, context.getHand());
            }
        }
        info.setReturnValue(InteractionResult.SUCCESS);
    }
}
