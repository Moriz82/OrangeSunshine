package moriz.orangesunshine.screen;

import moriz.orangesunshine.block.entity.MixingTableBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class MixingTableScreenHandler extends AbstractContainerMenu {
    /** The x of the first input slot. The input slots sit in a row, centred above the output slot at x 80. */
    public static final int INPUT_X = 62;
    public static final int SLOT_SIZE = 18;

    private final Container inventory;
    private final ContainerData propertyDelegate;
    public final MixingTableBlockEntity blockEntity;

    /** Binds the menu to the inventory of the block entity, on the server and on the client. */
    public MixingTableScreenHandler(int syncId, Inventory playerInventory, MixingTableBlockEntity blockEntity, ContainerData arrayPropertyDelegate) {
        super(PSScreenHandlers.MIXING_TABLE, syncId);
        checkContainerSize(blockEntity, MixingTableBlockEntity.OUTPUT_SLOT + 1);
        this.inventory = blockEntity;
        this.inventory.startOpen(playerInventory.player);
        this.propertyDelegate = arrayPropertyDelegate;
        this.blockEntity = blockEntity;

        for (int slot = 0; slot < MixingTableBlockEntity.INPUT_SLOTS; slot++) {
            this.addSlot(new Slot(inventory, slot, INPUT_X + slot * SLOT_SIZE, 11));
        }
        this.addSlot(new Slot(inventory, MixingTableBlockEntity.OUTPUT_SLOT, 80, 59) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });


        addPlayerInventory(playerInventory);
        addPlayerHotbar(playerInventory);

        addDataSlots(arrayPropertyDelegate);
    }

    public boolean isCrafting() {
        return propertyDelegate.get(0) > 0;
    }

    public int getScaledProgress() {
        int progress = this.propertyDelegate.get(0);
        int maxProgress = this.propertyDelegate.get(1);  // Max Progress
        int progressArrowSize = 26; // This is the width in pixels of your arrow

        return maxProgress != 0 && progress != 0 ? progress * progressArrowSize / maxProgress : 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int invSlot) {
        ItemStack newStack = ItemStack.EMPTY;
        Slot slot = this.slots.get(invSlot);
        if (slot.hasItem()) {
            ItemStack originalStack = slot.getItem();
            newStack = originalStack.copy();
            if (invSlot < this.inventory.getContainerSize()) {
                if (!this.moveItemStackTo(originalStack, this.inventory.getContainerSize(), this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(originalStack, 0, this.inventory.getContainerSize(), false)) {
                return ItemStack.EMPTY;
            }

            if (originalStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (originalStack.getCount() == newStack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, originalStack);
        }

        return newStack;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.inventory.stillValid(player);
    }

    private void addPlayerInventory(Inventory playerInventory) {
        for (int i = 0; i < 3; ++i) {
            for (int l = 0; l < 9; ++l) {
                this.addSlot(new Slot(playerInventory, l + i * 9 + 9, 8 + l * 18, 84 + i * 18));
            }
        }
    }

    private void addPlayerHotbar(Inventory playerInventory) {
        for (int i = 0; i < 9; ++i) {
            this.addSlot(new Slot(playerInventory, i, 8 + i * 18, 142));
        }
    }
}
