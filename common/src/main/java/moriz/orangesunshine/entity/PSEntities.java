package moriz.orangesunshine.entity;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.item.PSItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;

/**
 * Entity types. {@code clientTrackingRange} is in chunks: the server sends an entity to a player
 * up to that many chunks times 16 blocks away, capped by the view distance. The 1.20.1 rift used
 * Fabric's {@code trackRangeBlocks(80)} (5 chunks).
 */
public interface PSEntities {
    EntityType<RealityRiftEntity> REALITY_RIFT = register("reality_rift",
            EntityType.Builder.<RealityRiftEntity>of(RealityRiftEntity::new, MobCategory.MISC)
                    .updateInterval(3).clientTrackingRange(5).sized(2F, 2F));
    /** The juniper boats (ruling P3-R33), built like the vanilla wood boats. Each drops its own item. */
    EntityType<Boat> JUNIPER_BOAT = register("juniper_boat",
            boat(EntityType.Builder.of((type, level) -> new Boat(type, level, () -> PSItems.JUNIPER_BOAT), MobCategory.MISC)));
    EntityType<ChestBoat> JUNIPER_CHEST_BOAT = register("juniper_chest_boat",
            boat(EntityType.Builder.of((type, level) -> new ChestBoat(type, level, () -> PSItems.JUNIPER_CHEST_BOAT), MobCategory.MISC)));

    static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, OrangeSunshine.id(name));
        EntityType<T> type = builder.build(key);
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, OrangeSunshine.id(name), type);
    }

    /** The settings of every vanilla wood boat and chest boat in 1.21.11 {@code EntityType}. */
    private static <T extends Entity> EntityType.Builder<T> boat(EntityType.Builder<T> builder) {
        return builder.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10);
    }

    static void bootstrap() {
        // Force eager entity type initialization during common bootstrap so
        // loader-specific client events don't trigger late registry writes.
        EntityType<?> ignoredRift = REALITY_RIFT;
        PSTradeOffers.bootstrap();
    }
}
