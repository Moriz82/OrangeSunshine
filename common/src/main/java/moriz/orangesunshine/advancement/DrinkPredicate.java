package moriz.orangesunshine.advancement;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.fluid.AlcoholicFluid;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.alcohol.DrinkTypes;
import moriz.orangesunshine.fluid.container.FluidContainer;
import net.minecraft.advancements.criterion.MinMaxBounds;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.predicates.DataComponentPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * The item sub-predicate {@code orangesunshine:drink} (ruling P3-R43 Q1): the fluid container holds
 * the drink that the item shows. Each field is optional:
 * <ul>
 *   <li>{@code fluid}: the fluid id, such as {@code orangesunshine:red_grapes}.</li>
 *   <li>{@code drink}: the drink name that {@link DrinkTypes} gives the fluid's state, such as
 *       {@code wine} for any wine variation. Only an alcoholic fluid has one.</li>
 *   <li>{@code maturation}: the bounds of the maturation attribute.</li>
 * </ul>
 * Only an item stack holds a drink, so any other component holder never matches.
 */
public record DrinkPredicate(Optional<SimpleFluid> fluid, Optional<String> drink, MinMaxBounds.Ints maturation) implements DataComponentPredicate {
    public static final Codec<DrinkPredicate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SimpleFluid.KNOWN_CODEC.optionalFieldOf("fluid").forGetter(DrinkPredicate::fluid),
            Codec.STRING.optionalFieldOf("drink").forGetter(DrinkPredicate::drink),
            MinMaxBounds.Ints.CODEC.optionalFieldOf("maturation", MinMaxBounds.Ints.ANY).forGetter(DrinkPredicate::maturation)
    ).apply(instance, DrinkPredicate::new));

    public static final DataComponentPredicate.Type<DrinkPredicate> TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_PREDICATE_TYPE,
            OrangeSunshine.id("drink"), new DataComponentPredicate.ConcreteType<>(CODEC));

    /** Registers {@link #TYPE}: Fabric at mod init, NeoForge in the {@code DATA_COMPONENT_PREDICATE_TYPE} register event. */
    public static void bootstrap() {
    }

    @Override
    public boolean matches(DataComponentGetter components) {
        if (!(components instanceof ItemStack stack)) {
            return false;
        }
        FluidContainer container = FluidContainer.of(stack, null);
        if (container == null) {
            return false;
        }
        SimpleFluid held = container.getFluid(stack);
        if (held.isEmpty() || fluid.isPresent() && fluid.get() != held) {
            return false;
        }
        if (drink.isPresent() && !(held instanceof AlcoholicFluid alcoholic && alcoholic.getDrinkType(stack).drinkName().equals(drink.get()))) {
            return false;
        }
        return maturation.matches(AlcoholicFluid.MATURATION.get(stack));
    }
}
