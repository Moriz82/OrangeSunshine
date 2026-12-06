package moriz.orangesunshine.block.entity;

import moriz.orangesunshine.recipe.MachineInput;
import moriz.orangesunshine.recipe.MixingTableRecipe;
import moriz.orangesunshine.recipe.PSRecipes;
import moriz.orangesunshine.screen.MixingTableScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The mixing table: {@link #INPUT_SLOTS} input slots (0 to 2) and the output slot
 * {@link #OUTPUT_SLOT}. A recipe takes one item per ingredient.
 */
public class MixingTableBlockEntity extends SyncedBlockEntity
        implements MenuProvider, ImplementedInventory, WorldlyContainer {

    public static final int INPUT_SLOTS = MixingTableRecipe.MAX_INGREDIENTS;
    public static final int OUTPUT_SLOT = INPUT_SLOTS;
    private static final int[] INPUT_SLOT_INDICES = IntStream.range(0, INPUT_SLOTS).toArray();
    private static final int[] OUTPUT_SLOT_INDICES = {OUTPUT_SLOT};

    private final NonNullList<ItemStack> inventory = NonNullList.withSize(INPUT_SLOTS + 1, ItemStack.EMPTY);
    protected final ContainerData propertyDelegate = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> maxProgress;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> progress = value;
                case 1 -> maxProgress = value;
                default -> {
                }
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };
    private int progress;
    private int maxProgress = 72;

    public MixingTableBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.MIXING_TABLE_BLOCK_ENTITY, pos, state);
    }

    /** The output, or else the first filled input slot. */
    public ItemStack getRenderStack() {
        if (!getItem(OUTPUT_SLOT).isEmpty()) {
            return getItem(OUTPUT_SLOT);
        }
        return input().items().stream().filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
    }

    /** Only the machine fills the output slot. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot != OUTPUT_SLOT;
    }

    /** Hoppers insert into the input slots from the top and the sides, and extract the output from below. */
    @Override
    public int[] getSlotsForFace(Direction direction) {
        return direction == Direction.DOWN ? OUTPUT_SLOT_INDICES : INPUT_SLOT_INDICES;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot != OUTPUT_SLOT && direction != Direction.DOWN && MachineInput.acceptsAutomated(inventory.subList(0, INPUT_SLOTS), slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot == OUTPUT_SLOT && direction == Direction.DOWN;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public NonNullList<ItemStack> getItems() {
        return inventory;
    }

    @Override
    protected void writeData(ValueOutput output) {
        super.writeData(output);
        output.store("items", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(inventory));
        output.putInt("mixing_table.progress", progress);
    }

    @Override
    protected void readData(ValueInput input) {
        super.readData(input);
        List<ItemStack> items = input.read("items", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < inventory.size(); i++) {
            inventory.set(i, i < items.size() ? items.get(i) : ItemStack.EMPTY);
        }
        progress = input.getIntOr("mixing_table.progress", 0);
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new MixingTableScreenHandler(syncId, playerInventory, this, propertyDelegate);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) {
            return;
        }

        if (isOutputSlotEmptyOrReceivable()) {
            if (hasRecipe(level)) {
                increaseCraftProgress();
                setChanged();

                if (hasCraftingFinished()) {
                    craftItem(level);
                    resetProgress();
                }
            } else {
                resetProgress();
            }
        } else if (progress != 0) {
            // A full output stops the table. Mark it changed once, not on every stalled tick.
            resetProgress();
            setChanged();
        }
    }

    private void resetProgress() {
        progress = 0;
    }

    private void craftItem(Level level) {
        Optional<RecipeHolder<MixingTableRecipe>> recipe = getCurrentRecipe(level);
        if (recipe.isEmpty()) {
            return;
        }

        MachineInput input = input();
        Optional<int[]> slots = recipe.get().value().matchingSlots(input);
        if (slots.isEmpty()) {
            return;
        }
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        for (int slot : slots.get()) {
            removeItem(slot, 1);
        }
        setItem(OUTPUT_SLOT, result.copyWithCount(getItem(OUTPUT_SLOT).getCount() + result.getCount()));
    }

    private boolean hasCraftingFinished() {
        return progress >= maxProgress;
    }

    private void increaseCraftProgress() {
        progress++;
    }

    private boolean hasRecipe(Level level) {
        Optional<RecipeHolder<MixingTableRecipe>> recipe = getCurrentRecipe(level);
        if (recipe.isEmpty()) {
            return false;
        }

        ItemStack result = recipe.get().value().assemble(input(), level.registryAccess());
        return canInsertAmountIntoOutputSlot(result) && canInsertItemIntoOutputSlot(result.getItem());
    }

    private Optional<RecipeHolder<MixingTableRecipe>> getCurrentRecipe(Level level) {
        return level.getServer().getRecipeManager().getRecipeFor(PSRecipes.MIXING_TABLE_TYPE, input(), level);
    }

    private MachineInput input() {
        return new MachineInput(inventory.subList(0, INPUT_SLOTS));
    }

    private boolean canInsertItemIntoOutputSlot(Item item) {
        return getItem(OUTPUT_SLOT).isEmpty() || getItem(OUTPUT_SLOT).is(item);
    }

    private boolean canInsertAmountIntoOutputSlot(ItemStack result) {
        return getItem(OUTPUT_SLOT).getCount() + result.getCount() <= getItem(OUTPUT_SLOT).getMaxStackSize();
    }

    private boolean isOutputSlotEmptyOrReceivable() {
        return getItem(OUTPUT_SLOT).isEmpty()
                || getItem(OUTPUT_SLOT).getCount() < getItem(OUTPUT_SLOT).getMaxStackSize();
    }
}
