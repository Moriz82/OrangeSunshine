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
import java.util.Optional;

/**
 * A mixing table recipe: 1 to {@link #MAX_INGREDIENTS} ingredients, one item each, in any slot
 * order. The L16 rule of feature spec 8 applies: every ingredient is in some input slot, and an
 * item that matches no ingredient blocks the match. A second stack of an ingredient does not.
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

    /** The L16 rule of {@link MachineRecipe#matchingSlots(List, MachineInput)}. */
    @Override
    public boolean matches(MachineInput input, Level level) {
        return !level.isClientSide() && matchingSlots(input).isPresent();
    }

    /** The input slot that each ingredient takes its item from, in ingredient order, or empty when the recipe does not match. */
    public Optional<int[]> matchingSlots(MachineInput input) {
        return MachineRecipe.matchingSlots(recipeItems, input);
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
