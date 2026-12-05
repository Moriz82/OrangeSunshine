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
 * The menu of a {@link ProcessingMachineBlockEntity}, in the L16 layout: the input slots left of
 * the arrow, the output slot right of it, then the player inventory. The slot count comes from the
 * block entity. {@link #inputX} and {@link #inputY} place the input slots, and the GUI textures
 * ({@code textures/gui/<machine>_gui.png}) draw their frames at the same places.
 */
public class ProcessingMachineMenu extends AbstractContainerMenu {
    public static final int SLOT_SIZE = 18;
    public static final int INPUT_X = 30;
    public static final int INPUT_Y = 17;
    public static final int OUTPUT_X = 124;
    public static final int OUTPUT_Y = 35;
    /** The input slots of the fridge and the two compounders fill a grid of three columns and rows. */
    private static final int COLUMNS = 3;
    /** The middle row and the centre of the grid: where a machine with up to 3 input slots puts them. */
    private static final int GRID_MIDDLE_ROW_Y = INPUT_Y + SLOT_SIZE;
    private static final int GRID_CENTER_X = INPUT_X + COLUMNS * SLOT_SIZE / 2;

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

        int inputs = blockEntity.getInputSlots();
        for (int slot = 0; slot < inputs; slot++) {
            addSlot(new Slot(blockEntity, slot, inputX(inputs, slot), inputY(inputs, slot)));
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

    /**
     * The x of input slot {@code slot} of a machine with {@code inputs} input slots. Up to 3
     * slots lie in a row in the middle of the grid's area, more fill the 3 column grid.
     */
    public static int inputX(int inputs, int slot) {
        return inputs > COLUMNS ? INPUT_X + slot % COLUMNS * SLOT_SIZE : GRID_CENTER_X - inputs * SLOT_SIZE / 2 + slot * SLOT_SIZE;
    }

    /** The y of input slot {@code slot} of a machine with {@code inputs} input slots. */
    public static int inputY(int inputs, int slot) {
        return inputs > COLUMNS ? INPUT_Y + slot / COLUMNS * SLOT_SIZE : GRID_MIDDLE_ROW_Y;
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
