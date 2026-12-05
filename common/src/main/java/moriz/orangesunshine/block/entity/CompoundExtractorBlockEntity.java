package moriz.orangesunshine.block.entity;

import moriz.orangesunshine.recipe.PSRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The compound extractor: 9 input slots, 1 output slot, {@code orangesunshine:compound_extractor} recipes. */
public class CompoundExtractorBlockEntity extends ProcessingMachineBlockEntity {
    public static final int INPUT_SLOTS = 9;

    public CompoundExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.COMPOUND_EXTRACTOR, pos, state, INPUT_SLOTS, PSRecipes.COMPOUND_EXTRACTOR_TYPE);
    }
}
