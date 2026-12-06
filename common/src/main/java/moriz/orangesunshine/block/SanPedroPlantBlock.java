package moriz.orangesunshine.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import moriz.orangesunshine.PSTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The San Pedro cactus. Shears on a mature one (age 15) cut a {@code san_pedro_plant} cutting to
 * replant (feature spec section 6), and the cut segment starts growing again.
 *
 * <p>It stands on a San Pedro or on {@code #minecraft:sand} (ruling P3-R46). The vanilla cactus
 * accepts only a cactus or sand below, so a grown segment would break at its next shape update.
 */
public class SanPedroPlantBlock extends CactusBlock {
    /** The age at which a vanilla cactus may grow a cactus flower on its top. */
    private static final int FLOWER_AGE = 8;

    public SanPedroPlantBlock(Properties settings) {
        super(settings);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(PSTags.Items.SHEAR_TOOLS) || state.getValue(AGE) < MAX_AGE) {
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

    /**
     * Grows like a cactus, but never grows a vanilla cactus flower. The 1.20.1 San Pedro had none,
     * and the flower cannot stand on a San Pedro: it would break at once and drop a free
     * {@code cactus_flower}. At the flower age it only ages, as the cactus does when it grows no flower.
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE) != FLOWER_AGE) {
            super.randomTick(state, level, pos, random);
        } else if (level.isEmptyBlock(pos.above())) {
            level.setBlock(pos, state.setValue(AGE, FLOWER_AGE + 1), Block.UPDATE_NONE);
        }
    }

    /** The vanilla cactus rule, with a San Pedro instead of a cactus below. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(direction);
            if (level.getBlockState(side).isSolid() || level.getFluidState(side).is(FluidTags.LAVA)) {
                return false;
            }
        }
        BlockState below = level.getBlockState(pos.below());
        return (below.is(this) || below.is(BlockTags.SAND)) && !level.getBlockState(pos.above()).liquid();
    }
}
