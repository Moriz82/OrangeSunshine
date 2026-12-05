package moriz.orangesunshine.block.entity;

import moriz.orangesunshine.recipe.PSRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The compound compressor: 9 input slots, 1 output slot, {@code orangesunshine:compound_compressor} recipes. */
public class CompoundCompressorBlockEntity extends ProcessingMachineBlockEntity {
    public static final int INPUT_SLOTS = 9;

    public CompoundCompressorBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.COMPOUND_COMPRESSOR, pos, state, INPUT_SLOTS, PSRecipes.COMPOUND_COMPRESSOR_TYPE);
    }
}
