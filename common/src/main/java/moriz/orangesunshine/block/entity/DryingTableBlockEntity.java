package moriz.orangesunshine.block.entity;

import java.util.Optional;
import java.util.stream.IntStream;
import moriz.orangesunshine.recipe.DryingRecipe;
import moriz.orangesunshine.recipe.PSRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The drying table (feature spec 8, ruling P3-R29). Drying takes the recipe's time, which is the
 * config {@code dryingTableTickDuration} unless the recipe sets {@code cookingTime}. The table
 * reads it when the recipe starts. Drying advances only while the table sees the sky; under a
 * roof it pauses and keeps its progress.
 */
public class DryingTableBlockEntity extends BlockEntityWithInventory {
    private static final int OUTPUT_SLOT_INDEX = 0;
    private static final int[] INPUT_SLOTS = new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9};
    private static final int[] OUTPUT_SLOTS = new int[] {OUTPUT_SLOT_INDEX};

    private int ticksAlive;
    private float heatRatio;
    /** {@link #dryingTicks} / {@link #cookingTime}; the client gets it from the menu and the block update. */
    private float dryingProgress;
    /** The ticks the current recipe has dried. */
    private int dryingTicks;
    private boolean isCooking;
    /** The ticks the current recipe needs ({@link DryingRecipe#getCookingTime}); 0 until it is known. */
    private int cookingTime;

    public final ContainerData propertyDelegate = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int)(heatRatio * 1000);
                case 1 -> (int)(dryingProgress * 1000);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> heatRatio = value / 1000F;
                case 1 -> dryingProgress = value / 1000F;
                default -> {
                }
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public DryingTableBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.DRYING_TABLE, pos, state, 10);
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, DryingTableBlockEntity entity) {
        entity.tick(level);
    }

    public float getHeatRatio() {
        return heatRatio;
    }

    public float getDryingProgress() {
        return dryingProgress;
    }

    /** The ticks the current recipe needs, 0 when the table dries nothing. */
    public int getCookingTime() {
        return isCooking ? cookingTime : 0;
    }

    private void setDryingTicks(int ticks) {
        dryingTicks = ticks;
        dryingProgress = cookingTime > 0 ? (float) ticks / cookingTime : 0;
    }

    public void tick(ServerLevel level) {
        float oldProgress = dryingProgress;
        float oldHeat = heatRatio;
        BlockPos pos = getBlockPos();

        if (++ticksAlive % 30 == 0) {
            float light = level.getMaxLocalRawBrightness(pos) / 15F;
            float temperature = !level.isEmptyBlock(pos)
                    ? level.getBiome(pos).value().getBaseTemperature() * 0.75F + 0.25F
                    : 0;
            heatRatio = Mth.clamp((light * light * temperature) * (light * light * temperature), 0, 1);

            if (level.getRainLevel(1) > 0
                    && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).getY() == pos.getY() + 1) {
                setDryingTicks(0);
            }

            if (!Mth.equal(oldHeat, heatRatio)) {
                level.updateNeighbourForOutputSignal(pos, getBlockState().getBlock());
            }
        }

        if (isCooking && cookingTime <= 0) {
            // A table saved before it stored the cooking time.
            cookingTime = getRecipe().map(recipe -> Math.max(1, recipe.value().getCookingTime())).orElse(0);
            isCooking = cookingTime > 0;
            setDryingTicks(Math.round(dryingProgress * cookingTime));
        }

        if (isCooking) {
            if (level.canSeeSky(pos.above())) {
                setDryingTicks(dryingTicks + 1);

                int delta = (int)((1 - Mth.clamp(dryingProgress, 0, 1)) * 100);
                if (delta == 0 || level.getGameTime() % delta == 0) {
                    for (int i = 0; i < 5; i++) {
                        level.sendParticles(ParticleTypes.SMOKE,
                                pos.getX() + level.getRandom().triangle(0.5F, 0.5F),
                                pos.getY() + 0.6F,
                                pos.getZ() + level.getRandom().triangle(0.5F, 0.5F),
                                2, 0, 0, 0, 0);
                    }
                }
            }

            if (dryingTicks >= cookingTime) {
                endDryingProcess();
                level.sendBlockUpdated(pos, getBlockState(), getBlockState(), 3);
            }
        } else {
            setDryingTicks(0);
        }

        if (!Mth.equal(oldProgress, dryingProgress) || !Mth.equal(oldHeat, heatRatio)) {
            level.updateNeighborsAt(pos, getBlockState().getBlock());
            level.sendBlockUpdated(pos, getBlockState(), getBlockState(), 3);
            setChanged();
        }
    }

    public Optional<RecipeHolder<DryingRecipe>> getRecipe() {
        if (!getItem(OUTPUT_SLOT_INDEX).isEmpty() || level == null || level.getServer() == null) {
            return Optional.empty();
        }
        return level.getServer().getRecipeManager().getRecipeFor(PSRecipes.DRYING_TYPE, getCraftingInput(), level);
    }

    private CraftingInput getCraftingInput() {
        return CraftingInput.of(3, 3, IntStream.rangeClosed(1, 9).mapToObj(this::getItem).toList());
    }

    public ItemStack craft() {
        if (level == null) {
            return ItemStack.EMPTY;
        }
        return getRecipe()
                .map(recipe -> recipe.value().assemble(getCraftingInput(), level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    public void endDryingProcess() {
        ItemStack result = craft();
        ItemStack output = getItem(OUTPUT_SLOT_INDEX);
        clearContent();

        if (output.isEmpty()) {
            output = result;
        } else {
            output.grow(result.getCount());
        }
        setItem(OUTPUT_SLOT_INDEX, output);
    }

    @Override
    protected void writeData(ValueOutput output) {
        super.writeData(output);
        output.putBoolean("cooking", isCooking);
        output.putFloat("heatRatio", heatRatio);
        output.putFloat("dryingProgress", dryingProgress);
        output.putInt("dryingTicks", dryingTicks);
        output.putInt("cookingTime", cookingTime);
    }

    @Override
    protected void readData(ValueInput input) {
        super.readData(input);
        isCooking = input.getBooleanOr("cooking", false);
        heatRatio = input.getFloatOr("heatRatio", 0);
        dryingProgress = input.getFloatOr("dryingProgress", 0);
        cookingTime = input.getIntOr("cookingTime", 0);
        // A table saved before it stored the ticks keeps its progress.
        dryingTicks = input.getIntOr("dryingTicks", Math.round(dryingProgress * cookingTime));
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void onInventoryChanged() {
        if (level != null && !level.isClientSide()) {
            Optional<RecipeHolder<DryingRecipe>> recipe = getRecipe();
            isCooking = recipe.isPresent();
            cookingTime = recipe.map(holder -> Math.max(1, holder.value().getCookingTime())).orElse(0);
            setDryingTicks(0);
        }

        super.onInventoryChanged();
    }

    /** Hoppers insert into the input slots from the top and the sides, and extract the output from below. */
    @Override
    public int[] getSlotsForFace(Direction direction) {
        return direction == Direction.DOWN ? OUTPUT_SLOTS : INPUT_SLOTS;
    }

    /** Each input slot holds one item; a hopper does not stack them ({@link #getMaxStackSize}). */
    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot != OUTPUT_SLOT_INDEX && direction != Direction.DOWN && getItem(slot).isEmpty();
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot == OUTPUT_SLOT_INDEX && direction == Direction.DOWN;
    }

    public ItemStack getStack(int slot) {
        return getItem(slot);
    }

    public void setStack(int slot, ItemStack stack) {
        setItem(slot, stack);
    }

    public void clear() {
        clearContent();
    }

    public void markDirty() {
        setChanged();
    }

    public int size() {
        return getContainerSize();
    }

    public int[] getAvailableSlots(Direction direction) {
        return getSlotsForFace(direction);
    }
}
