package moriz.orangesunshine.block.entity;

import moriz.orangesunshine.recipe.PSRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The tray: 1 input slot, 1 output slot, {@code orangesunshine:tray} recipes. */
public class TrayBlockEntity extends ProcessingMachineBlockEntity {
    public static final int INPUT_SLOTS = 1;

    public TrayBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.TRAY, pos, state, INPUT_SLOTS, PSRecipes.TRAY_TYPE);
    }
}
