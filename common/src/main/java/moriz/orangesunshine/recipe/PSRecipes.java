package moriz.orangesunshine.recipe;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

public interface PSRecipes {
    RecipeSerializer<FillRecepticalRecipe> FILL_RECEPTICAL = RecipeSerializer.register("orangesunshine:fill_receptical", new FillRecepticalRecipe.Serializer());
    RecipeSerializer<ChangeRecepticalRecipe> CHANGE_RECEPTICAL = RecipeSerializer.register("orangesunshine:change_receptical", new ChangeRecepticalRecipe.Serializer());
    RecipeSerializer<PouringRecipe> POUR_DRINK = RecipeSerializer.register("orangesunshine:pour_drink", new PouringRecipe.Serializer());
    RecipeSerializer<SmeltingFluidRecipe> SMELTING_RECEPTICAL = RecipeSerializer.register("orangesunshine:smelting_receptical", new SmeltingFluidRecipe.Serializer());
    RecipeSerializer<BottleRecipe> CRAFTING_SHAPED = RecipeSerializer.register("orangesunshine:crafting_shaped", new BottleRecipe.Serializer());
    RecipeSerializer<FluidAwareShapelessRecipe> SHAPELESS_FLUID = RecipeSerializer.register("orangesunshine:shapeless_fluid", new FluidAwareShapelessRecipe.Serializer());

    RecipeType<MashingRecipe> MASHING_TYPE = registerType("mashing");
    RecipeSerializer<MashingRecipe> MASHING = RecipeSerializer.register("orangesunshine:mashing", new MashingRecipe.Serializer());

    RecipeType<DryingRecipe> DRYING_TYPE = registerType("drying");
    RecipeSerializer<DryingRecipe> DRYING = RecipeSerializer.register("orangesunshine:drying", new DryingRecipe.Serializer());

    RecipeType<MortarPestleRecipe> MORTAR_PESTLE_TYPE = registerType("mortar_pestle_recipe");
    RecipeSerializer<MortarPestleRecipe> MORTAR_PESTLE = RecipeSerializer.register("orangesunshine:mortar_pestle_recipe", new MortarPestleRecipe.Serializer());

    RecipeType<MixingTableRecipe> MIXING_TABLE_TYPE = registerType("mixing");
    RecipeSerializer<MixingTableRecipe> MIXING_TABLE = RecipeSerializer.register("orangesunshine:mixing", new MixingTableRecipe.Serializer());

    /** The ticks of a fridge, compound extractor or compound compressor recipe that declares no {@code processingTime} (feature spec 8). */
    int MACHINE_TICKS = 1000;

    RecipeType<MachineRecipe> FRIDGE_TYPE = registerType("fridge");
    RecipeSerializer<MachineRecipe> FRIDGE = RecipeSerializer.register("orangesunshine:fridge", new MachineRecipe.Serializer(FRIDGE_TYPE, MACHINE_TICKS));

    RecipeType<MachineRecipe> COMPOUND_EXTRACTOR_TYPE = registerType("compound_extractor");
    RecipeSerializer<MachineRecipe> COMPOUND_EXTRACTOR = RecipeSerializer.register("orangesunshine:compound_extractor",
            new MachineRecipe.Serializer(COMPOUND_EXTRACTOR_TYPE, MACHINE_TICKS));

    RecipeType<MachineRecipe> COMPOUND_COMPRESSOR_TYPE = registerType("compound_compressor");
    RecipeSerializer<MachineRecipe> COMPOUND_COMPRESSOR = RecipeSerializer.register("orangesunshine:compound_compressor",
            new MachineRecipe.Serializer(COMPOUND_COMPRESSOR_TYPE, MACHINE_TICKS));

    /** The ticks of a bunsen burner recipe that declares no {@code processingTime} (feature spec 8). */
    int BUNSEN_BURNER_TICKS = 400;
    /** The ticks of a tray recipe that declares no {@code processingTime} (feature spec 8). */
    int TRAY_TICKS = 600;

    RecipeType<MachineRecipe> BUNSEN_BURNER_TYPE = registerType("bunsen_burner");
    RecipeSerializer<MachineRecipe> BUNSEN_BURNER = RecipeSerializer.register("orangesunshine:bunsen_burner",
            new MachineRecipe.Serializer(BUNSEN_BURNER_TYPE, BUNSEN_BURNER_TICKS));

    RecipeType<MachineRecipe> TRAY_TYPE = registerType("tray");
    RecipeSerializer<MachineRecipe> TRAY = RecipeSerializer.register("orangesunshine:tray",
            new MachineRecipe.Serializer(TRAY_TYPE, TRAY_TICKS));

    @SuppressWarnings("unchecked")
    static <T extends net.minecraft.world.item.crafting.Recipe<?>> RecipeType<T> registerType(String name) {
        return Registry.register(BuiltInRegistries.RECIPE_TYPE,
                OrangeSunshine.id(name),
                new RecipeType<T>() {
                    @Override public String toString() { return "orangesunshine:" + name; }
                });
    }

    static void bootstrap() { }
}
