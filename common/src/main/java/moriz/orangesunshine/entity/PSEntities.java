package moriz.orangesunshine.entity;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Entity types. {@code clientTrackingRange} is in chunks: the server sends an entity to a player
 * up to that many chunks times 16 blocks away, capped by the view distance. The 1.20.1 types used
 * Fabric's {@code trackRangeBlocks}: 64 blocks for the molotov (4 chunks), 80 for the rift (5).
 */
public interface PSEntities {
    EntityType<MolotovCocktailEntity> MOLOTOV_COCKTAIL = register("molotov_cocktail",
            EntityType.Builder.<MolotovCocktailEntity>of(MolotovCocktailEntity::new, MobCategory.MISC)
                    .updateInterval(10).clientTrackingRange(4).sized(0.1F, 0.1F));
    EntityType<RealityRiftEntity> REALITY_RIFT = register("reality_rift",
            EntityType.Builder.<RealityRiftEntity>of(RealityRiftEntity::new, MobCategory.MISC)
                    .updateInterval(3).clientTrackingRange(5).sized(2F, 2F));

    static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, OrangeSunshine.id(name));
        EntityType<T> type = builder.build(key);
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, OrangeSunshine.id(name), type);
    }

    static void bootstrap() {
        // Force eager entity type initialization during common bootstrap so
        // loader-specific client events don't trigger late registry writes.
        EntityType<?> ignoredMolotov = MOLOTOV_COCKTAIL;
        EntityType<?> ignoredRift = REALITY_RIFT;
        PSTradeOffers.bootstrap();
    }
}
