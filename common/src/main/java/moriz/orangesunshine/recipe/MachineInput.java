package moriz.orangesunshine.recipe;

import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** The input slots of a machine, for a recipe that takes several items in any slot order. */
public record MachineInput(List<ItemStack> items) implements RecipeInput {
    public MachineInput {
        items = List.copyOf(items);
    }

    /**
     * Final review B I-2: whether a hopper or pipe may put {@code stack} into input {@code slot}.
     * It may not fill an empty input slot while another input slot holds the same item, so one
     * ingredient never takes the slots that another ingredient needs. It may top up its own slot.
     */
    public static boolean acceptsAutomated(List<ItemStack> inputs, int slot, ItemStack stack) {
        if (!inputs.get(slot).isEmpty()) {
            return true;
        }
        for (int other = 0; other < inputs.size(); other++) {
            if (other != slot && ItemStack.isSameItemSameComponents(inputs.get(other), stack)) {
                return false;
            }
        }
        return true;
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
