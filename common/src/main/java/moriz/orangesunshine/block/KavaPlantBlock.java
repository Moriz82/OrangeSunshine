package moriz.orangesunshine.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The wild kava plant (Piper methysticum) of jungle biomes (feature spec judgment call 13, R24).
 * It is no crop: it has no growth stages, grows on soil like a bush and drops kava root.
 */
public class KavaPlantBlock extends VegetationBlock {
    public static final MapCodec<KavaPlantBlock> CODEC = simpleCodec(KavaPlantBlock::new);
    private static final VoxelShape SHAPE = Block.column(12.0, 0.0, 13.0);

    public KavaPlantBlock(Properties settings) {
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
}
