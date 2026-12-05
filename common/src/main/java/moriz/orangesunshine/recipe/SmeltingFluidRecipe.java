package moriz.orangesunshine.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;

/**
 * Recipe that alters a container's fluid when cooked in a furnace. The {@code item} ingredient is
 * optional: without it the recipe matches any container that holds the fluid (feature spec 15.5).
 *
 * Example, {@code fluids/hot_coffee}. A {@code result} without its own {@code result} stack keeps the container item:
 *
 *  {
 *    "type": "orangesunshine:smelting_receptical",
 *    "cookingtime": 200,
 *    "experience": 0.2,
 *    "input": {
 *      "fluid": "orangesunshine:coffee"
 *    },
 *    "result": {
 *      "attributes": {
 *        "warmth": {
 *          "type": "add",
 *          "value": 1
 *        }
 *      }
 *    }
 *  }
 */
public class SmeltingFluidRecipe extends SmeltingRecipe {
    private final FluidIngredient fluid;
    private final Optional<Ingredient> item;
    private final FluidModifyingResult result;

    private WeakReference<ItemStack> lastQueriedStack = new WeakReference<>(null);

    public SmeltingFluidRecipe(
            String group,
            CookingBookCategory category,
            FluidIngredient fluid,
            Optional<Ingredient> item,
            FluidModifyingResult result,
            float experience,
            int cookingTime
    ) {
        super(group, category, item.orElseGet(RecipeUtils::fluidContainers), result.result(), experience, cookingTime);
        this.fluid = fluid;
        this.item = item;
        this.result = result;
    }

    public String getGroup() {
        return group();
    }

    public CookingBookCategory getCategory() {
        return category();
    }

    public FluidIngredient getFluid() {
        return fluid;
    }

    /** The declared item ingredient, empty for a recipe that matches by the fluid alone. */
    public Optional<Ingredient> getItem() {
        return item;
    }

    public FluidModifyingResult getResult() {
        return result;
    }

    public List<Ingredient> getIngredients() {
        return List.of(input());
    }

    public float getExperience() {
        return experience();
    }

    public int getCookingTime() {
        return cookingTime();
    }

    public ItemStack getResult(HolderLookup.Provider registries) {
        ItemStack stack = lastQueriedStack.get();
        return stack == null ? result().copy() : result.applyTo(stack);
    }

    @Override
    @SuppressWarnings("unchecked")
    public RecipeSerializer<SmeltingRecipe> getSerializer() {
        return (RecipeSerializer<SmeltingRecipe>)(RecipeSerializer<?>)PSRecipes.SMELTING_RECEPTICAL;
    }

    /**
     * A recipe without an item ingredient is not placeable: the furnace input set would get every
     * fluid container, so a shift-click would move a lava bucket into the input slot, not the fuel slot.
     */
    @Override
    public PlacementInfo placementInfo() {
        return item.isPresent() ? super.placementInfo() : PlacementInfo.NOT_PLACEABLE;
    }

    /** A recipe without an item ingredient has no recipe book entry (its input is a fluid). */
    @Override
    public boolean isSpecial() {
        return item.isEmpty();
    }

    @Override
    public boolean matches(SingleRecipeInput inventory, Level level) {
        ItemStack stack = inventory.item();
        lastQueriedStack = new WeakReference<>(stack.copy());
        return item.map(ingredient -> ingredient.test(stack)).orElse(true) && fluid.test(stack);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput inventory, HolderLookup.Provider registries) {
        ItemStack stack = inventory.item();
        lastQueriedStack = new WeakReference<>(stack.copy());
        return result.applyTo(stack);
    }

    static class Serializer implements RecipeSerializer<SmeltingFluidRecipe> {
        private static final MapCodec<SmeltingFluidRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                com.mojang.serialization.Codec.STRING.optionalFieldOf("group", "").forGetter(SmeltingFluidRecipe::getGroup),
                CookingBookCategory.CODEC.fieldOf("category").orElse(CookingBookCategory.MISC).forGetter(SmeltingFluidRecipe::getCategory),
                FluidIngredient.CODEC.fieldOf("input").forGetter(SmeltingFluidRecipe::getFluid),
                Ingredient.CODEC.optionalFieldOf("item").forGetter(SmeltingFluidRecipe::getItem),
                FluidModifyingResult.CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
                com.mojang.serialization.Codec.FLOAT.fieldOf("experience").forGetter(SmeltingFluidRecipe::getExperience),
                com.mojang.serialization.Codec.INT.optionalFieldOf("cookingtime", 200).forGetter(SmeltingFluidRecipe::getCookingTime)
        ).apply(instance, SmeltingFluidRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, SmeltingFluidRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8,
                SmeltingFluidRecipe::getGroup,
                CookingBookCategory.STREAM_CODEC,
                SmeltingFluidRecipe::getCategory,
                FluidIngredient.STREAM_CODEC,
                SmeltingFluidRecipe::getFluid,
                Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC,
                SmeltingFluidRecipe::getItem,
                ByteBufCodecs.fromCodecWithRegistriesTrusted(FluidModifyingResult.CODEC),
                recipe -> recipe.result,
                ByteBufCodecs.FLOAT,
                SmeltingFluidRecipe::getExperience,
                ByteBufCodecs.VAR_INT,
                SmeltingFluidRecipe::getCookingTime,
                SmeltingFluidRecipe::new
        );

        @Override
        public MapCodec<SmeltingFluidRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SmeltingFluidRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
