package moriz.orangesunshine.screen;

import moriz.orangesunshine.block.entity.ProcessingMachineBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The menu of a {@link ProcessingMachineBlockEntity}, in the L16 layout: the input slots in a
 * grid of three columns, the output slot right of the arrow, then the player inventory. The slot
 * count comes from the block entity.
 */
public class ProcessingMachineMenu extends AbstractContainerMenu {
    public static final int SLOT_SIZE = 18;
    public static final int INPUT_X = 30;
    public static final int INPUT_Y = 17;
    public static final int OUTPUT_X = 124;
    public static final int OUTPUT_Y = 35;
    private static final int COLUMNS = 3;

    public final ProcessingMachineBlockEntity blockEntity;
    private final ContainerData data;
    private final int machineSlots;

    public ProcessingMachineMenu(int syncId, Inventory inventory, ProcessingMachineBlockEntity blockEntity, ContainerData data) {
        super(menuType(blockEntity), syncId);
        this.blockEntity = blockEntity;
        this.data = data;
        this.machineSlots = blockEntity.getContainerSize();
        checkContainerSize(blockEntity, machineSlots);
        checkContainerDataCount(data, 2);
        blockEntity.startOpen(inventory.player);

        for (int slot = 0; slot < blockEntity.getInputSlots(); slot++) {
            addSlot(new Slot(blockEntity, slot, INPUT_X + slot % COLUMNS * SLOT_SIZE, INPUT_Y + slot / COLUMNS * SLOT_SIZE));
        }
        addSlot(new Slot(blockEntity, blockEntity.getOutputSlot(), OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    /** The menu type of the machine's block entity type. */
    private static MenuType<ProcessingMachineMenu> menuType(ProcessingMachineBlockEntity blockEntity) {
        return PSScreenHandlers.processingMachine(blockEntity.getType());
    }

    /** True while the machine runs a recipe. */
    public boolean isProcessing() {
        return data.get(0) > 0 && data.get(1) > 0;
    }

    /** The progress scaled to {@code width} pixels. */
    public int getScaledProgress(int width) {
        int progress = data.get(0);
        int total = data.get(1);
        return total > 0 ? Math.min(width, progress * width / total) : 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, blockEntity.getInputSlots(), false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        blockEntity.stopOpen(player);
    }
}
