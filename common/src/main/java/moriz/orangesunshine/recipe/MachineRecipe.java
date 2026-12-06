package moriz.orangesunshine.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.HolderLookup;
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

/**
 * A recipe of the fridge, the compound extractor, the compound compressor, the bunsen burner or
 * the tray (feature spec 8 and 9.1): 1 to {@link #MAX_INGREDIENTS} ingredients in any input slot, one result, and the ticks it
 * takes. The machine takes one item of each ingredient per result.
 */
public class MachineRecipe implements Recipe<MachineInput> {
    /** The restored machines have 9 input slots. */
    public static final int MAX_INGREDIENTS = 9;

    private final Serializer serializer;
    private final List<Ingredient> ingredients;
    private final ItemStack result;
    private final int processingTime;

    public MachineRecipe(Serializer serializer, List<Ingredient> ingredients, ItemStack result, int processingTime) {
        this.serializer = serializer;
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.processingTime = processingTime;
    }

    /**
     * The L16 rule (feature spec 8): every ingredient is in some input slot, empty slots do not
     * count, and an item that matches no ingredient blocks the match.
     */
    @Override
    public boolean matches(MachineInput input, Level level) {
        return matchingSlots(input).isPresent();
    }

    /**
     * The input slot that each ingredient takes its item from, in ingredient order, or empty when
     * the recipe does not match. Two ingredients share a slot only when its stack has an item for
     * each of them, so a hopper can stack two equal ingredients in one slot.
     */
    public Optional<int[]> matchingSlots(MachineInput input) {
        return matchingSlots(ingredients, input);
    }

    /**
     * The L16 rule for any machine recipe (the mixing table too): the input slot that each of
     * {@code ingredients} takes its item from, in ingredient order, or empty when an item matches no
     * ingredient or an ingredient finds no item. Two ingredients share a slot only when its stack has
     * an item for each of them. A second stack of an ingredient does not block the match.
     */
    public static Optional<int[]> matchingSlots(List<Ingredient> ingredients, MachineInput input) {
        List<Integer> filled = new ArrayList<>();
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (!stack.isEmpty()) {
                if (ingredients.stream().noneMatch(ingredient -> ingredient.test(stack))) {
                    return Optional.empty();
                }
                filled.add(slot);
            }
        }
        int[] slots = new int[ingredients.size()];
        return assign(ingredients, input, filled, 0, new int[input.size()], slots) ? Optional.of(slots) : Optional.empty();
    }

    /** Assigns a filled slot with an unused item to each ingredient from {@code index} on. */
    private static boolean assign(List<Ingredient> ingredients, MachineInput input, List<Integer> filled, int index, int[] used, int[] slots) {
        if (index == ingredients.size()) {
            return true;
        }
        for (int slot : filled) {
            ItemStack stack = input.getItem(slot);
            if (used[slot] < stack.getCount() && ingredients.get(index).test(stack)) {
                used[slot]++;
                slots[index] = slot;
                if (assign(ingredients, input, filled, index + 1, used, slots)) {
                    return true;
                }
                used[slot]--;
            }
        }
        return false;
    }

    @Override
    public ItemStack assemble(MachineInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public RecipeSerializer<MachineRecipe> getSerializer() {
        return serializer;
    }

    @Override
    public RecipeType<MachineRecipe> getType() {
        return serializer.type;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(ingredients);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    public List<Ingredient> getIngredients() {
        return ingredients;
    }

    public ItemStack getResult() {
        return result;
    }

    public int getProcessingTime() {
        return processingTime;
    }

    /** The serializer of one machine's recipe type. {@code processingTime} is optional and defaults to {@code defaultTicks}. */
    public static class Serializer implements RecipeSerializer<MachineRecipe> {
        private final RecipeType<MachineRecipe> type;
        private final MapCodec<MachineRecipe> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec;

        public Serializer(RecipeType<MachineRecipe> type, int defaultTicks) {
            this.type = type;
            codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    ingredientList().fieldOf("ingredients").forGetter(MachineRecipe::getIngredients),
                    ItemStack.STRICT_CODEC.fieldOf("result").forGetter(MachineRecipe::getResult),
                    Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("processingTime", defaultTicks).forGetter(MachineRecipe::getProcessingTime)
            ).apply(instance, (ingredients, result, ticks) -> new MachineRecipe(this, ingredients, result, ticks)));
            streamCodec = StreamCodec.composite(
                    ByteBufCodecs.collection(ArrayList::new, Ingredient.CONTENTS_STREAM_CODEC),
                    MachineRecipe::getIngredients,
                    ItemStack.STREAM_CODEC,
                    MachineRecipe::getResult,
                    ByteBufCodecs.VAR_INT,
                    MachineRecipe::getProcessingTime,
                    (ingredients, result, ticks) -> new MachineRecipe(this, ingredients, result, ticks));
        }

        private static Codec<List<Ingredient>> ingredientList() {
            return Ingredient.CODEC.listOf().validate(list -> {
                if (list.isEmpty()) {
                    return DataResult.error(() -> "Recipe has no ingredients");
                }
                if (list.size() > MAX_INGREDIENTS) {
                    return DataResult.error(() -> "Recipe has more than " + MAX_INGREDIENTS + " ingredients");
                }
                return DataResult.success(list);
            });
        }

        @Override
        public MapCodec<MachineRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
