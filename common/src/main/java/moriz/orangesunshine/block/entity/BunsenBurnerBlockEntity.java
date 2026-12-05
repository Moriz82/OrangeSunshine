package moriz.orangesunshine.block.entity;

import moriz.orangesunshine.recipe.PSRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The bunsen burner: 2 input slots, 1 output slot, {@code orangesunshine:bunsen_burner} recipes. */
public class BunsenBurnerBlockEntity extends ProcessingMachineBlockEntity {
    public static final int INPUT_SLOTS = 2;

    public BunsenBurnerBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.BUNSEN_BURNER, pos, state, INPUT_SLOTS, PSRecipes.BUNSEN_BURNER_TYPE);
    }
}
