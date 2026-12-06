package moriz.orangesunshine.block.entity;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.jetbrains.annotations.Nullable;
import moriz.orangesunshine.recipe.MachineInput;
import moriz.orangesunshine.recipe.MachineRecipe;
import moriz.orangesunshine.screen.ProcessingMachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A machine with input slots, one output slot and a {@link MachineRecipe} type: the fridge, the
 * compound extractor, the compound compressor, the bunsen burner and the tray (feature spec 8). Hoppers insert into the input
 * slots from the top and the sides and extract the output from below. The progress is saved. A
 * machine without a matching recipe does no work: its ticker returns early until its inventory
 * changes.
 */
public abstract class ProcessingMachineBlockEntity extends SyncedBlockEntity implements WorldlyContainer, MenuProvider {
    private final int inputSlots;
    private final int[] inputSlotIndices;
    private final int[] outputSlotIndices;
    private final NonNullList<ItemStack> items;
    private final RecipeManager.CachedCheck<MachineInput, MachineRecipe> recipeCheck;

    private int progress;
    private int processingTime;
    /** The recipe the progress belongs to, or null when the machine runs none (also in a world saved before it was stored). */
    private @Nullable ResourceKey<Recipe<?>> recipeId;
    /** True after a tick found no work. The next inventory change clears it. */
    private boolean idle;

    /** Progress (0) and the current recipe's ticks (1), for the menu. */
    public final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? progress : processingTime;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                progress = value;
            } else {
                processingTime = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    protected ProcessingMachineBlockEntity(BlockEntityType<? extends ProcessingMachineBlockEntity> type, BlockPos pos, BlockState state,
            int inputSlots, RecipeType<MachineRecipe> recipeType) {
        super(type, pos, state);
        this.inputSlots = inputSlots;
        this.inputSlotIndices = IntStream.range(0, inputSlots).toArray();
        this.outputSlotIndices = new int[] {inputSlots};
        this.items = NonNullList.withSize(inputSlots + 1, ItemStack.EMPTY);
        this.recipeCheck = RecipeManager.createCheck(recipeType);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ProcessingMachineBlockEntity machine) {
        if (machine.idle || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<ItemStack> inputs = machine.items.subList(0, machine.inputSlots);
        Optional<RecipeHolder<MachineRecipe>> recipe = inputs.stream().allMatch(ItemStack::isEmpty)
                ? Optional.empty()
                : machine.recipeCheck.getRecipeFor(new MachineInput(inputs), serverLevel);
        if (recipe.isEmpty() || !machine.canOutput(recipe.get().value().getResult())) {
            machine.stop();
            return;
        }
        // Progress belongs to one recipe: inputs that change to another recipe start it from 0.
        ResourceKey<Recipe<?>> id = recipe.get().id();
        if (machine.recipeId != null && !id.equals(machine.recipeId)) {
            machine.progress = 0;
        }
        machine.recipeId = id;
        MachineRecipe value = recipe.get().value();
        machine.processingTime = value.getProcessingTime();
        if (++machine.progress >= machine.processingTime) {
            machine.finish(value);
        }
        machine.setChanged();
    }

    /** True when the output slot can take {@code result}. */
    private boolean canOutput(ItemStack result) {
        ItemStack output = items.get(getOutputSlot());
        return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
                && output.getCount() + result.getCount() <= Math.min(output.getMaxStackSize(), getMaxStackSize(output));
    }

    /** Takes one item per ingredient and adds the result to the output slot. */
    private void finish(MachineRecipe recipe) {
        MachineInput input = new MachineInput(items.subList(0, inputSlots));
        recipe.matchingSlots(input).ifPresent(slots -> {
            for (int slot : slots) {
                items.get(slot).shrink(1);
            }
            ItemStack output = items.get(getOutputSlot());
            if (output.isEmpty()) {
                items.set(getOutputSlot(), recipe.getResult().copy());
            } else {
                output.grow(recipe.getResult().getCount());
            }
        });
        progress = 0;
    }

    /**
     * Stops without work: the progress resets, and the machine stays idle until its inventory
     * changes. It marks itself changed only when the progress was not 0 yet, so an idle machine
     * never marks its chunk for saving.
     */
    private void stop() {
        boolean hadProgress = progress != 0 || processingTime != 0;
        progress = 0;
        processingTime = 0;
        recipeId = null;
        if (hadProgress) {
            setChanged();
        }
        idle = true;
    }

    public int getInputSlots() {
        return inputSlots;
    }

    public int getOutputSlot() {
        return inputSlots;
    }

    public int getProgress() {
        return progress;
    }

    /** The ticks of the recipe the machine runs, 0 when it runs none. */
    public int getProcessingTime() {
        return processingTime;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player player) {
        return new ProcessingMachineMenu(syncId, inventory, this, data);
    }

    // Container

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    /** Every inventory change ends the idle state, also a change of a stack in place (a menu slot). */
    @Override
    public void setChanged() {
        idle = false;
        super.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    /** Only the machine fills the output slot. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot != getOutputSlot();
    }

    @Override
    public int[] getSlotsForFace(Direction direction) {
        return direction == Direction.DOWN ? outputSlotIndices : inputSlotIndices;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot != getOutputSlot() && direction != Direction.DOWN && MachineInput.acceptsAutomated(items.subList(0, inputSlots), slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot == getOutputSlot() && direction == Direction.DOWN;
    }

    /** Drops every slot when the block is removed. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, this);
        }
    }

    // Saving

    @Override
    protected void writeData(ValueOutput output) {
        super.writeData(output);
        output.store("items", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(items));
        output.putInt("progress", progress);
        output.putInt("processingTime", processingTime);
        output.storeNullable("recipe", Recipe.KEY_CODEC, recipeId);
    }

    @Override
    protected void readData(ValueInput input) {
        super.readData(input);
        List<ItemStack> saved = input.read("items", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int slot = 0; slot < items.size(); slot++) {
            items.set(slot, slot < saved.size() ? saved.get(slot) : ItemStack.EMPTY);
        }
        progress = input.getIntOr("progress", 0);
        processingTime = input.getIntOr("processingTime", 0);
        recipeId = input.read("recipe", Recipe.KEY_CODEC).orElse(null);
        idle = false;
    }
}
