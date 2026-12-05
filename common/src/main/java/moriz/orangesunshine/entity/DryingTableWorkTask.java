package moriz.orangesunshine.entity;

import java.util.Arrays;
import java.util.Optional;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.entity.DryingTableBlockEntity;
import moriz.orangesunshine.recipe.DryingRecipe;
import moriz.orangesunshine.recipe.PSRecipes;
import moriz.orangesunshine.recipe.RecipeUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.behavior.WorkAtPoi;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;

/**
 * ShmokeStackz's work at its job site, the drying table (ruling P3-R51). It takes the dried
 * output into the villager's inventory. When every input slot is empty and the villager carries
 * enough of one drying recipe's ingredient, it puts one item into each input slot, so the table
 * starts that recipe. It never touches a load that is still drying. The work package of
 * {@link ShmokeStackzTaskListProvider} holds it.
 */
public class DryingTableWorkTask extends WorkAtPoi {
    private static final TagKey<Block> DRYING_TABLES =
            TagKey.create(Registries.BLOCK, OrangeSunshine.id("drying_tables"));
    private static final int OUTPUT_SLOT = 0;

    /** Public so that the GameTests can run one work step without the villager's brain. */
    @Override
    public void useWorkstation(ServerLevel level, Villager villager) {
        Optional<GlobalPos> jobSite = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        if (jobSite.isEmpty()) {
            return;
        }

        BlockPos pos = jobSite.get().pos();
        if (!level.getBlockState(pos).is(DRYING_TABLES) || !(level.getBlockEntity(pos) instanceof DryingTableBlockEntity table)) {
            return;
        }

        ItemStack output = table.getStack(OUTPUT_SLOT);
        if (!output.isEmpty()) {
            table.setStack(OUTPUT_SLOT, ItemStack.EMPTY);
            ItemStack remainder = villager.getInventory().addItem(output);
            if (!remainder.isEmpty()) {
                villager.spawnAtLocation(level, remainder);
            }
        }

        // The hopper input slots: every face but the bottom.
        int[] inputSlots = table.getAvailableSlots(Direction.UP);
        if (Arrays.stream(inputSlots).anyMatch(slot -> !table.getStack(slot).isEmpty())) {
            return;
        }
        findDryingRecipe(level, villager.getInventory(), inputSlots.length).ifPresent(recipe -> {
            Ingredient ingredient = recipe.value().getInput();
            for (int slot : inputSlots) {
                RecipeUtils.consume(villager.getInventory(), ingredient::test).ifPresent(item -> table.setStack(slot, item));
            }
        });
    }

    /** A drying recipe whose ingredient the inventory holds at least {@code items} of. */
    private static Optional<RecipeHolder<DryingRecipe>> findDryingRecipe(ServerLevel level, SimpleContainer inventory, int items) {
        return level.recipeAccess().getRecipes().stream()
                .filter(recipe -> recipe.value().getType() == PSRecipes.DRYING_TYPE)
                .map(DryingTableWorkTask::castDryingRecipe)
                .filter(recipe -> count(inventory, recipe.value().getInput()) >= items)
                .findFirst();
    }

    private static int count(SimpleContainer inventory, Ingredient ingredient) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && ingredient.test(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private static RecipeHolder<DryingRecipe> castDryingRecipe(RecipeHolder<?> recipe) {
        return (RecipeHolder<DryingRecipe>) recipe;
    }
}
