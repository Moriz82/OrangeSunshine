package moriz.orangesunshine.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

public record OptionalFluidIngredient(Optional<FluidIngredient> fluid, Optional<Ingredient> receptical)
        implements Predicate<ItemStack> {
    public static final OptionalFluidIngredient EMPTY = new OptionalFluidIngredient(Optional.empty(), Optional.empty());

    /**
     * The object form: {"receptical": ingredient, "fluid": fluid ingredient}. A recipe slot needs a
     * receptical (vanilla rejects an empty ingredient), so a missing one is a parse error.
     */
    private static final Codec<OptionalFluidIngredient> OBJECT_CODEC = RecordCodecBuilder.<OptionalFluidIngredient>create(instance -> instance.group(
            FluidIngredient.CODEC.optionalFieldOf("fluid").forGetter(OptionalFluidIngredient::fluid),
            Ingredient.CODEC.optionalFieldOf("receptical").forGetter(OptionalFluidIngredient::receptical)
    ).apply(instance, OptionalFluidIngredient::new)).validate(ingredient -> ingredient.receptical().isPresent()
            ? DataResult.success(ingredient)
            : DataResult.error(() -> "fluid ingredient without a receptical"));

    /**
     * A plain ingredient ({@code "minecraft:paper"}, {@code "#tag"} or a list of item ids), or the
     * object form when a fluid is needed. Since 1.21.2 an ingredient is no longer a JSON object, so the
     * receptical and the fluid cannot share one object as they did before.
     */
    public static final Codec<OptionalFluidIngredient> CODEC = Codec.either(Ingredient.CODEC, OBJECT_CODEC).xmap(
            either -> either.map(ingredient -> new OptionalFluidIngredient(Optional.empty(), Optional.of(ingredient)), Function.identity()),
            ingredient -> ingredient.fluid().isEmpty() && ingredient.receptical().isPresent()
                    ? Either.left(ingredient.receptical().get())
                    : Either.right(ingredient)
    );

    public static final Codec<NonNullList<OptionalFluidIngredient>> LIST_CODEC = CODEC.listOf().xmap(
            values -> {
                NonNullList<OptionalFluidIngredient> list = NonNullList.createWithCapacity(values.size());
                list.addAll(values);
                return list;
            },
            List::copyOf
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, OptionalFluidIngredient> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(FluidIngredient.STREAM_CODEC),
            OptionalFluidIngredient::fluid,
            ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC),
            OptionalFluidIngredient::receptical,
            OptionalFluidIngredient::new
    );

    public boolean isEmpty() {
        return fluid.isEmpty() && receptical.isEmpty();
    }

    @Override
    public boolean test(ItemStack stack) {
        return fluid.map(value -> value.test(stack)).orElse(true)
                && receptical.map(value -> value.test(stack)).orElse(true);
    }
}
