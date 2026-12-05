package moriz.orangesunshine.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A small mushroom plant (red and brown shrooms, Psilocybe cubensis). It grows where a vanilla
 * mushroom grows: on mycelium, podzol or nylium, or in low light on a solid block. Like a vanilla
 * mushroom it spreads slowly to nearby free spots, but bone meal does not grow it into a huge
 * mushroom.
 */
public class ShroomBlock extends VegetationBlock {
    public static final MapCodec<ShroomBlock> CODEC = simpleCodec(ShroomBlock::new);
    private static final VoxelShape SHAPE = Block.column(6.0, 0.0, 6.0);
    /** Vanilla mushrooms stop spreading when this many of them stand around one. */
    private static final int CROWD = 5;
    /** The light level from which a mushroom needs a mushroom soil. */
    private static final int MAX_LIGHT = 13;

    public ShroomBlock(Properties settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends VegetationBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return floor.isSolidRender();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState floor = level.getBlockState(pos.below());
        return floor.is(BlockTags.MUSHROOM_GROW_BLOCK)
                || level.getRawBrightness(pos, 0) < MAX_LIGHT && mayPlaceOn(floor, level, pos.below());
    }

    /** Spreads like {@code MushroomBlock.randomTick}. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(25) != 0) {
            return;
        }
        int room = CROWD;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 1, 4))) {
            if (level.getBlockState(near).is(this) && --room <= 0) {
                return;
            }
        }
        BlockPos from = pos;
        BlockPos to = from.offset(random.nextInt(3) - 1, random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
        for (int step = 0; step < 4; step++) {
            if (level.isEmptyBlock(to) && state.canSurvive(level, to)) {
                from = to;
            }
            to = from.offset(random.nextInt(3) - 1, random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
        }
        if (level.isEmptyBlock(to) && state.canSurvive(level, to)) {
            level.setBlock(to, state, Block.UPDATE_CLIENTS);
        }
    }
}
