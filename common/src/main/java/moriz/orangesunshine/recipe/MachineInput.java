package moriz.orangesunshine.recipe;

import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** The input slots of a machine, for a recipe that takes several items in any slot order. */
public record MachineInput(List<ItemStack> items) implements RecipeInput {
    public MachineInput {
        items = List.copyOf(items);
    }

    @Override
    public ItemStack getItem(int index) {
        return items.get(index);
    }

    @Override
    public int size() {
        return items.size();
    }
}
