package moriz.orangesunshine.item;

import moriz.orangesunshine.substance.DoseEngine;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * A block item that is also eaten, like sweet berries: used on a block it places its plant,
 * used in the air it is eaten. Its dose comes from the substance files
 * ({@link DoseEngine#applyItemDose}), as for {@link EdibleItem}.
 */
public class EdibleBlockItem extends BlockItem {
    public EdibleBlockItem(Block block, Properties settings) {
        super(block, settings);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        DoseEngine.applyItemDose(user, stack, ItemStack.EMPTY);
        return super.finishUsingItem(stack, level, user);
    }
}
