package moriz.orangesunshine.block;

import moriz.orangesunshine.item.PSItems;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A poppy cut with shears (L16 mechanic, feature spec section 6). When it is mature, a glass
 * bottle collects its opium: the player gets {@code opium_bottle_0} and the plant is used up.
 */
public class CutPoppyBlock extends DrugCropBlock {
    public CutPoppyBlock(Properties settings) {
        super(settings);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.GLASS_BOTTLE) || state.getValue(getAgeProperty()) < getMaxAge(state)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide()) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(PSItems.OPIUM_BOTTLE_0)));
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.destroyBlock(pos, false, player);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Cuts a poppy at {@code pos} into a young cut poppy that keeps growing on the soil the poppy stood on. */
    public static void cut(Level level, BlockPos pos) {
        level.setBlock(pos, PSBlocks.CUT_POPPY_BLOCK.defaultBlockState().setValue(NATURAL, true), Block.UPDATE_ALL);
    }
}
