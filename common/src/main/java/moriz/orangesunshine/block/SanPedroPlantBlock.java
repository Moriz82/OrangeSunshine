package moriz.orangesunshine.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The San Pedro cactus. Shears on a mature one (age 15) cut a {@code san_pedro_plant} cutting to
 * replant (feature spec section 6), and the cut segment starts growing again.
 */
public class SanPedroPlantBlock extends CactusBlock {
    public SanPedroPlantBlock(Properties settings) {
        super(settings);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.SHEARS) || state.getValue(AGE) < MAX_AGE) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide()) {
            // The cutting is the item with the block's id. asItem() is san_pedro_seeds, the last block item registered for it.
            Item cutting = BuiltInRegistries.ITEM.getValue(BuiltInRegistries.BLOCK.getKey(this));
            Block.popResourceFromFace(level, pos, hit.getDirection(), new ItemStack(cutting));
            level.setBlock(pos, state.setValue(AGE, 0), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }
}
