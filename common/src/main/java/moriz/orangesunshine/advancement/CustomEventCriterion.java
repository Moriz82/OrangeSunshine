package moriz.orangesunshine.advancement;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.advancements.criterion.ContextAwarePredicate;
import net.minecraft.advancements.criterion.EntityPredicate;
import net.minecraft.advancements.criterion.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** {@code orangesunshine:custom}: a named game event, such as {@code feed_villager}. Conditions: {@code event}. */
public class CustomEventCriterion extends SimpleCriterionTrigger<CustomEventCriterion.Conditions> {
    @Override
    public Codec<Conditions> codec() {
        return Conditions.CODEC;
    }

    /** A trigger for the event {@code event}. It fires only for a server player. */
    public Trigger createTrigger(String event) {
        return player -> {
            if (player instanceof ServerPlayer serverPlayer) {
                trigger(serverPlayer, conditions -> conditions.event().equals(event));
            }
        };
    }

    public interface Trigger {
        void trigger(Player player);
    }

    public record Conditions(Optional<ContextAwarePredicate> player, String event) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                Codec.STRING.fieldOf("event").forGetter(Conditions::event)
        ).apply(instance, Conditions::new));
    }
}
