package moriz.orangesunshine.block.entity;

import moriz.orangesunshine.recipe.PSRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The fridge: 9 input slots, 1 output slot, {@code orangesunshine:fridge} recipes. */
public class FridgeBlockEntity extends ProcessingMachineBlockEntity {
    public static final int INPUT_SLOTS = 9;

    public FridgeBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.FRIDGE, pos, state, INPUT_SLOTS, PSRecipes.FRIDGE_TYPE);
    }
}
