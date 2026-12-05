package moriz.orangesunshine.advancement;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceState;
import net.minecraft.advancements.criterion.ContextAwarePredicate;
import net.minecraft.advancements.criterion.EntityPredicate;
import net.minecraft.advancements.criterion.SimpleCriterionTrigger;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code orangesunshine:drug_effects_changed}: a dose changed the player's substances. Conditions:
 * {@code substances}, substance ids or aliases that must all be dosed (in any phase) at the same
 * time. An id that names no substance never matches.
 */
public class DrugEffectsChangedCriterion extends SimpleCriterionTrigger<DrugEffectsChangedCriterion.Conditions> {
    @Override
    public Codec<Conditions> codec() {
        return Conditions.CODEC;
    }

    public void trigger(ServerPlayer player, SubstanceState state, SubstanceIndex index) {
        trigger(player, conditions -> conditions.matches(state, index));
    }

    public record Conditions(Optional<ContextAwarePredicate> player, List<Identifier> substances) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                Identifier.CODEC.listOf().fieldOf("substances").forGetter(Conditions::substances)
        ).apply(instance, Conditions::new));

        boolean matches(SubstanceState state, SubstanceIndex index) {
            for (Identifier id : substances) {
                int s = index.indexOf(id);
                if (s < 0 || state.phase(s) == Phase.NONE) {
                    return false;
                }
            }
            return true;
        }
    }
}
