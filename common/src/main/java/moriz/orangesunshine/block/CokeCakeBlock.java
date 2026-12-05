package moriz.orangesunshine.block;

import moriz.orangesunshine.substance.DoseEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A cake whose every eaten slice doses the {@code coke_cake} item source (FS 4.2, cocaine oral light). */
public class CokeCakeBlock extends CakeBlock {
    public CokeCakeBlock(Properties settings) {
        super(settings);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        InteractionResult result = super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide() && result.consumesAction()) {
            DoseEngine.applyItemDose(player, new ItemStack(this), ItemStack.EMPTY);
        }
        return result;
    }
}
