package moriz.orangesunshine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * The damage types are data: {@code data/orangesunshine/damage_type/}. {@link #MOLOTOV} and
 * {@link #SELF_MOLOTOV} have no source since the molotov cocktail was removed. They stay
 * registered so old death messages still resolve.
 */
public interface PSDamageTypes {
    ResourceKey<DamageType> ALCOHOL_POSIONING = register("alcohol_poisoning");
    ResourceKey<DamageType> RESPIRATORY_FAILURE = register("respiratory_failure");
    ResourceKey<DamageType> STROKE = register("stroke");
    ResourceKey<DamageType> HEART_FAILURE = register("heart_failure");
    ResourceKey<DamageType> HEART_ATTACK = register("heart_attack");
    ResourceKey<DamageType> KIDNEY_FAILURE = register("kidney_failure");
    ResourceKey<DamageType> IN_SLEEP = register("in_sleep");
    ResourceKey<DamageType> OVER_EATING = register("over_eating");
    ResourceKey<DamageType> MOLOTOV = register("molotov");
    ResourceKey<DamageType> SELF_MOLOTOV = register("self_molotov");
    ResourceKey<DamageType> OVERDOSE = register("overdose");

    static DamageSource create(Level world, ResourceKey<DamageType> type) {
        return new DamageSource(world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type));
    }

    static DamageSource create(Level world, Entity source, @Nullable Entity attacker, ResourceKey<DamageType> type) {
        return new DamageSource(world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), source, attacker);
    }

    private static ResourceKey<DamageType> register(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, OrangeSunshine.id(name));
    }
}
