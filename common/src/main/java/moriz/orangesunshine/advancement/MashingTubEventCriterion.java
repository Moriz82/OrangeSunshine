package moriz.orangesunshine.advancement;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import moriz.orangesunshine.fluid.SimpleFluid;
import net.minecraft.advancements.criterion.ContextAwarePredicate;
import net.minecraft.advancements.criterion.EntityPredicate;
import net.minecraft.advancements.criterion.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code orangesunshine:mashed_item}: a player's deposit made the mash tub contents match a recipe,
 * so the stew starts (ruling P3-R43 Q3). Conditions: {@code fluid}, the recipe's output fluid.
 */
public class MashingTubEventCriterion extends SimpleCriterionTrigger<MashingTubEventCriterion.Conditions> {
    @Override
    public Codec<Conditions> codec() {
        return Conditions.CODEC;
    }

    public void trigger(ServerPlayer player, SimpleFluid output) {
        trigger(player, conditions -> conditions.fluid().map(fluid -> fluid == output).orElse(true));
    }

    public record Conditions(Optional<ContextAwarePredicate> player, Optional<SimpleFluid> fluid) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                SimpleFluid.KNOWN_CODEC.optionalFieldOf("fluid").forGetter(Conditions::fluid)
        ).apply(instance, Conditions::new));
    }
}
