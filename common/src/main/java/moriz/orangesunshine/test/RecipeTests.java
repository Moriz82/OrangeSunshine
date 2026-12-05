package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.fluid.CoffeeFluid;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.recipe.FillRecepticalRecipe;
import moriz.orangesunshine.recipe.MachineInput;
import moriz.orangesunshine.recipe.MixingTableRecipe;
import moriz.orangesunshine.recipe.PSRecipes;
import moriz.orangesunshine.recipe.SmeltingFluidRecipe;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * GameTests of the recipe bugs that feature spec section 15 lists: a fluid-only furnace recipe
 * (15.5), a fill recipe that must not replace another fluid (15.7), the cocaine fill recipe that
 * {@code cocaine_syringe} shadowed (15.1) and the mixing table that ignored all but its first
 * ingredient (15.6).
 */
final class RecipeTests {
    static final String FLUID_ONLY = "fluid_only_recipe_loads_and_matches";
    static final String FILL_OVERWRITE = "fill_does_not_replace_other_fluid";
    static final String COCAINE_FILL = "cocaine_fill_recipe_reachable";
    static final String MIXING = "mixing_needs_all_ingredients";
    static final String COCAINE_POUR = "cocaine_cup_pours_into_syringe";

    private RecipeTests() {
    }

    /**
     * {@code fluids/hot_coffee} declares only a fluid, no item ingredient. It loads, a container of
     * coffee matches it in the furnace and warms by one step, and an empty container does not match.
     */
    static void fluidOnlyRecipeLoadsAndMatches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeHolder<?> holder = recipe(helper, "fluids/hot_coffee");
        helper.assertTrue(holder.value() instanceof SmeltingFluidRecipe, "fluids/hot_coffee is a smelting fluid recipe");
        SmeltingFluidRecipe recipe = (SmeltingFluidRecipe) holder.value();

        ItemStack coffee = MachineTests.filled(PSItems.STONE_CUP, PSFluids.COFFEE, null);
        helper.assertTrue(recipe.matches(new SingleRecipeInput(coffee), level), "a stone cup of coffee matches fluids/hot_coffee");
        Optional<? extends RecipeHolder<?>> found = level.getServer().getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(coffee), level);
        helper.assertTrue(found.isPresent() && found.get().id().equals(holder.id()),
                "the furnace finds fluids/hot_coffee for a stone cup of coffee, got " + found.map(RecipeHolder::id).orElse(null));
        ItemStack warm = recipe.assemble(new SingleRecipeInput(coffee), level.registryAccess());
        helper.assertTrue(MutableFluidContainer.of(warm).getFluid() == PSFluids.COFFEE, "the result still holds coffee");
        helper.assertValueEqual(CoffeeFluid.WARMTH.get(coffee) + 1, CoffeeFluid.WARMTH.get(warm), "warmth of the cooked coffee");

        helper.assertTrue(!recipe.matches(new SingleRecipeInput(new ItemStack(PSItems.STONE_CUP)), level),
                "an empty stone cup does not match fluids/hot_coffee");
        helper.succeed();
    }

    /**
     * A container that holds another fluid does not take the coffee fill recipe's inputs: the
     * recipe would replace its fluid. An empty container and one that holds coffee do.
     */
    static void fillDoesNotReplaceOtherFluid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeHolder<?> holder = recipe(helper, "fluids/holder_with_coffee");
        FillRecepticalRecipe recipe = (FillRecepticalRecipe) holder.value();
        List<ItemStack> inputs = List.of(new ItemStack(Items.WATER_BUCKET), new ItemStack(PSItems.COFFEE_BEANS),
                new ItemStack(PSItems.COFFEE_BEANS));

        // The stone cup is the recipe's receptical (suitable_hot_drink_recepticals), the glass bottle is not.
        for (Item container : List.of(PSItems.STONE_CUP, Items.GLASS_BOTTLE)) {
            ItemStack wheatHop = MachineTests.filled(container, PSFluids.WHEAT_HOP, null);
            CraftingInput grid = grid(inputs, wheatHop);
            helper.assertTrue(!recipe.matches(grid, level), "a " + wheatHop.getItem() + " of wheat_hop matches the coffee fill recipe");
            Optional<? extends RecipeHolder<?>> found = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
            helper.assertTrue(found.isEmpty(), "a " + wheatHop.getItem() + " of wheat_hop and the coffee fill inputs match "
                    + found.map(RecipeHolder::id).orElse(null));
        }

        helper.assertTrue(recipe.matches(grid(inputs, new ItemStack(PSItems.STONE_CUP)), level),
                "an empty stone cup matches the coffee fill recipe");
        ItemStack someCoffee = MutableFluidContainer.of(new ItemStack(PSItems.STONE_CUP)).withFluid(PSFluids.COFFEE).withLevel(1).asStack();
        helper.assertTrue(recipe.matches(grid(inputs, someCoffee), level), "a stone cup with some coffee matches the coffee fill recipe");
        helper.succeed();
    }

    /**
     * The cocaine fill recipe's own grid returns that recipe, and the syringe grid returns
     * {@code cocaine_syringe}: the fill recipe's receptical leaves out the syringe.
     */
    static void cocaineFillRecipeReachable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeHolder<?> holder = recipe(helper, "fluids/holder_with_cocaine");
        FillRecepticalRecipe fill = (FillRecepticalRecipe) holder.value();
        helper.assertTrue(fill.getReceptical().isPresent() && !fill.getReceptical().get().test(new ItemStack(PSItems.SYRINGE)),
                "the receptical of fluids/holder_with_cocaine leaves out the syringe");

        CraftingInput own = PSGameTests.ownGrid(fill).orElseThrow(() -> helper.assertionException("fluids/holder_with_cocaine has no own grid"));
        assertFinds(helper, own, "fluids/holder_with_cocaine");
        assertFinds(helper, CraftingInput.of(3, 1, List.of(new ItemStack(PSItems.COCAINE_POWDER), new ItemStack(PSItems.SYRINGE),
                new ItemStack(Items.WATER_BUCKET))), "cocaine_syringe");
        helper.succeed();
    }

    /**
     * Ruling P3-R26: the cup that {@code fluids/holder_with_cocaine} fills is a preparation vessel.
     * The fill recipe makes a cup of the cocaine fluid, the {@code fluids/pour_drink} recipe pours
     * that cup into an empty syringe, and the filled syringe injects a cocaine dose.
     */
    static void cocaineCupPoursIntoSyringe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager recipes = level.getServer().getRecipeManager();
        FillRecepticalRecipe fill = (FillRecepticalRecipe) recipe(helper, "fluids/holder_with_cocaine").value();
        CraftingInput own = PSGameTests.ownGrid(fill).orElseThrow(() -> helper.assertionException("fluids/holder_with_cocaine has no own grid"));
        assertFinds(helper, own, "fluids/holder_with_cocaine");
        ItemStack cup = fill.assemble(own, level.registryAccess());
        helper.assertTrue(!cup.is(PSItems.SYRINGE) && MutableFluidContainer.of(cup).getFluid() == PSFluids.COCAINE,
                "fluids/holder_with_cocaine makes a cup of cocaine, got " + cup);

        CraftingInput pour = CraftingInput.of(2, 1, List.of(cup.copy(), new ItemStack(PSItems.SYRINGE)));
        assertFinds(helper, pour, "fluids/pour_drink");
        ItemStack syringe = recipes.getRecipeFor(RecipeType.CRAFTING, pour, level).orElseThrow().value().assemble(pour, level.registryAccess());
        helper.assertTrue(syringe.is(PSItems.SYRINGE), "pouring the cup into a syringe gives " + syringe + ", expected a syringe");
        MutableFluidContainer held = MutableFluidContainer.of(syringe);
        helper.assertTrue(held.getFluid() == PSFluids.COCAINE && held.getLevel() > 0,
                "the poured syringe holds " + held.getLevel() + " of " + held.getFluid() + ", expected cocaine");

        int cocaine = SubstanceManager.current().indexOf(OrangeSunshine.id("cocaine"));
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            ItemDoseTests.reset(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, syringe);
            helper.assertTrue(ItemDoseTests.useOnce(helper, player).consumesAction(), "the syringe of cocaine is injected");
            float units = DrugProperties.of(player).getSubstances().effectiveUnits(cocaine);
            helper.assertTrue(units > 0, "cocaine units after injecting the poured syringe: " + units);
        }
        helper.succeed();
    }

    /**
     * The mixing table matches a recipe only when its input slots hold all of the recipe's
     * ingredients and nothing else, in any slot order: de-ionized water alone matches nothing, de-ionized
     * water and vinegar make eth_hcl in every arrangement, and a third item matches nothing.
     */
    static void mixingNeedsAllIngredients(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager recipes = level.getServer().getRecipeManager();
        ItemStack water = new ItemStack(PSItems.DE_IONIZED_WATER);
        ItemStack vinegar = new ItemStack(PSItems.VINEGAR);
        for (int slot = 0; slot < 3; slot++) {
            MachineInput alone = mixingInput(slot, water, -1, ItemStack.EMPTY);
            Optional<RecipeHolder<MixingTableRecipe>> found = recipes.getRecipeFor(PSRecipes.MIXING_TABLE_TYPE, alone, level);
            helper.assertTrue(found.isEmpty(), "de_ionized_water alone in slot " + slot + " matches " + found.map(RecipeHolder::id).orElse(null));
        }
        for (int waterSlot = 0; waterSlot < 3; waterSlot++) {
            for (int vinegarSlot = 0; vinegarSlot < 3; vinegarSlot++) {
                if (waterSlot == vinegarSlot) {
                    continue;
                }
                MachineInput both = mixingInput(waterSlot, water, vinegarSlot, vinegar);
                Optional<RecipeHolder<MixingTableRecipe>> found = recipes.getRecipeFor(PSRecipes.MIXING_TABLE_TYPE, both, level);
                String where = "de_ionized_water in slot " + waterSlot + " and vinegar in slot " + vinegarSlot;
                helper.assertTrue(found.isPresent(), where + " match no mixing recipe");
                helper.assertTrue(found.get().value().assemble(both, level.registryAccess()).is(PSItems.ETH_HCL),
                        where + " make " + found.get().value().assemble(both, level.registryAccess()) + ", expected eth_hcl");
            }
        }
        MachineInput extra = new MachineInput(List.of(water.copy(), vinegar.copy(), new ItemStack(Items.DIRT)));
        Optional<RecipeHolder<MixingTableRecipe>> found = recipes.getRecipeFor(PSRecipes.MIXING_TABLE_TYPE, extra, level);
        helper.assertTrue(found.isEmpty(), "de_ionized_water, vinegar and dirt match " + found.map(RecipeHolder::id).orElse(null));
        helper.succeed();
    }

    /** Three mixing table input slots: {@code first} in {@code firstSlot}, {@code second} in {@code secondSlot} (-1 for none). */
    private static MachineInput mixingInput(int firstSlot, ItemStack first, int secondSlot, ItemStack second) {
        List<ItemStack> slots = new ArrayList<>(List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        slots.set(firstSlot, first.copy());
        if (secondSlot >= 0) {
            slots.set(secondSlot, second.copy());
        }
        return new MachineInput(slots);
    }

    private static void assertFinds(GameTestHelper helper, CraftingInput grid, String expected) {
        ServerLevel level = helper.getLevel();
        String found = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(match -> match.id().identifier().getPath())
                .orElse("nothing");
        helper.assertValueEqual(expected, found, "recipe for the grid " + grid.items());
    }

    /** A 3x3 grid of {@code inputs}, then {@code receptical}. */
    private static CraftingInput grid(List<ItemStack> inputs, ItemStack receptical) {
        List<ItemStack> stacks = new ArrayList<>();
        inputs.forEach(stack -> stacks.add(stack.copy()));
        stacks.add(receptical.copy());
        while (stacks.size() < 9) {
            stacks.add(ItemStack.EMPTY);
        }
        return CraftingInput.of(3, 3, stacks);
    }

    /** The loaded recipe {@code orangesunshine:<path>}. */
    private static RecipeHolder<?> recipe(GameTestHelper helper, String path) {
        Optional<RecipeHolder<?>> holder = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, OrangeSunshine.id(path)));
        return holder.orElseThrow(() -> helper.assertionException("recipe orangesunshine:" + path + " is not loaded"));
    }
}
