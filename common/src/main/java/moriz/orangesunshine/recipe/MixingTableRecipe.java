package moriz.orangesunshine.recipe;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * A mixing table recipe: 1 to {@link #MAX_INGREDIENTS} ingredients, one item each, in any slot
 * order. The input slots must hold exactly the ingredients: no ingredient missing and no other item.
 */
public class MixingTableRecipe implements Recipe<MachineInput> {
    /** The mixing table has 3 input slots. */
    public static final int MAX_INGREDIENTS = 3;

    private final ItemStack output;
    private final List<Ingredient> recipeItems;

    public MixingTableRecipe(List<Ingredient> ingredients, ItemStack itemStack) {
        this.output = itemStack;
        this.recipeItems = List.copyOf(ingredients);
    }

    @Override
    public boolean matches(MachineInput input, Level level) {
        if (level.isClientSide()) {
            return false;
        }
        List<ItemStack> stacks = RecipeUtils.stacks(input).toList();
        return stacks.size() == recipeItems.size() && matchesInAnyOrder(stacks, 0, new boolean[recipeItems.size()]);
    }

    /** True when the stacks from {@code index} on each match a different ingredient that {@code used} leaves free. */
    private boolean matchesInAnyOrder(List<ItemStack> stacks, int index, boolean[] used) {
        if (index == stacks.size()) {
            return true;
        }
        for (int i = 0; i < recipeItems.size(); i++) {
            if (!used[i] && recipeItems.get(i).test(stacks.get(index))) {
                used[i] = true;
                if (matchesInAnyOrder(stacks, index + 1, used)) {
                    return true;
                }
                used[i] = false;
            }
        }
        return false;
    }

    @Override
    public ItemStack assemble(MachineInput input, net.minecraft.core.HolderLookup.Provider registries) {
        return output.copy();
    }

    @Override
    public RecipeSerializer<MixingTableRecipe> getSerializer() {
        return PSRecipes.MIXING_TABLE;
    }

    @Override
    public RecipeType<MixingTableRecipe> getType() {
        return PSRecipes.MIXING_TABLE_TYPE;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(recipeItems);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    public List<Ingredient> getIngredients() {
        return recipeItems;
    }

    public ItemStack getResult() {
        return output;
    }

    public static class Serializer implements RecipeSerializer<MixingTableRecipe> {
        public static final Serializer INSTANCE = new Serializer();

        private static final MapCodec<MixingTableRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                validateAmount(Ingredient.CODEC, MAX_INGREDIENTS).fieldOf("ingredients").forGetter(MixingTableRecipe::getIngredients),
                ItemStack.STRICT_CODEC.fieldOf("output").forGetter(MixingTableRecipe::getResult)
        ).apply(instance, MixingTableRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, MixingTableRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.collection(ArrayList::new, Ingredient.CONTENTS_STREAM_CODEC),
                MixingTableRecipe::getIngredients,
                ItemStack.STREAM_CODEC,
                MixingTableRecipe::getResult,
                MixingTableRecipe::new
        );

        private static com.mojang.serialization.Codec<List<Ingredient>> validateAmount(
                com.mojang.serialization.Codec<Ingredient> delegate, int max) {
            return delegate.listOf().validate(list -> {
                if (list.isEmpty()) {
                    return DataResult.error(() -> "Recipe has no ingredients!");
                }
                if (list.size() > max) {
                    return DataResult.error(() -> "Recipe has too many ingredients!");
                }
                return DataResult.success(list);
            });
        }

        @Override
        public MapCodec<MixingTableRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MixingTableRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
