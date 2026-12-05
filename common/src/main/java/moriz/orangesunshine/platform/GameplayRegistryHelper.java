package moriz.orangesunshine.platform;

import java.util.List;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * Registers furnace fuel, compost chances, flammability, axe stripping, villager trades and loot
 * injections through the loader. Call it during mod initialization, after the blocks and items exist.
 */
public interface GameplayRegistryHelper {
    /**
     * Makes {@code item} a furnace fuel. NeoForge reads furnace fuel only from the
     * {@code neoforge:furnace_fuels} data map, so on NeoForge the mod's data map file must hold
     * the same value.
     */
    void registerFuel(ItemLike item, int burnTicks);

    /**
     * Makes {@code item} compostable. NeoForge reads compost chances only from the
     * {@code neoforge:compostables} data map, so on NeoForge the mod's data map file must hold
     * the same value.
     */
    void registerCompostable(ItemLike item, float chance);

    /**
     * Makes {@code block} burn. The values have the meaning of vanilla {@code FireBlock.setFlammable}:
     * {@code igniteOdds} is the chance that fire spreads to the block, {@code burnOdds} the chance
     * that fire destroys it.
     */
    void registerFlammable(Block block, int igniteOdds, int burnOdds);

    /** Makes an axe strip {@code log} into {@code stripped}, keeping the block state properties they share. */
    void registerStrippable(Block log, Block stripped);

    /** Adds trades that a villager of {@code profession} can offer at {@code level} (1 to 5). */
    void addVillagerTrades(ResourceKey<VillagerProfession> profession, int level, List<VillagerTrades.ItemListing> listings);

    /**
     * Adds a pool to the loot table {@code target} each time the server loads its data. Both loaders
     * add it also when a data pack replaces the table, because NeoForge's loot event cannot tell a
     * data pack table from a vanilla one. The pool rolls once and, with the
     * chance {@code weight} (0 to 1), rolls the loot table {@code nested} in the same context.
     */
    void injectLoot(ResourceKey<LootTable> target, ResourceKey<LootTable> nested, float weight);

    /** The pool that {@link #injectLoot} adds. Each call builds a new pool. */
    static LootPool.Builder injectedPool(ResourceKey<LootTable> nested, float weight) {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .when(LootItemRandomChanceCondition.randomChance(weight))
                .add(NestedLootTable.lootTableReference(nested));
    }
}
