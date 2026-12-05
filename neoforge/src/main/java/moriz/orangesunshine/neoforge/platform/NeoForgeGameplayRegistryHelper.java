package moriz.orangesunshine.neoforge.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import moriz.orangesunshine.platform.GameplayRegistryHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

/**
 * Fuel and compost chances come from data maps
 * ({@code data/neoforge/data_maps/item/furnace_fuels.json} and {@code compostables.json}), so
 * {@link #registerFuel} and {@link #registerCompostable} do nothing here. The unit test
 * {@code NeoForgeDataMapsTest} keeps the files equal to {@code PSGameplay.FUELS} and
 * {@code PSGameplay.COMPOSTABLES}. Stripping and trades are applied when NeoForge fires
 * {@link BlockEvent.BlockToolModificationEvent} and {@link VillagerTradesEvent}. Loot injections
 * are added when NeoForge fires {@link LootTableLoadEvent}.
 */
public final class NeoForgeGameplayRegistryHelper implements GameplayRegistryHelper {
    private static final Map<Block, Block> STRIPPABLES = new ConcurrentHashMap<>();
    private static final List<Trades> TRADES = new CopyOnWriteArrayList<>();
    private static final List<Injection> INJECTIONS = new CopyOnWriteArrayList<>();
    private static final InjectedPairs INJECTED = new InjectedPairs();

    private record Trades(ResourceKey<VillagerProfession> profession, int level, List<VillagerTrades.ItemListing> listings) {
    }

    private record Injection(ResourceKey<LootTable> target, ResourceKey<LootTable> nested, float weight) {
    }

    /** Listens for the game bus events that this helper needs. Call it from the mod constructor. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(NeoForgeGameplayRegistryHelper::onToolModification);
        NeoForge.EVENT_BUS.addListener(NeoForgeGameplayRegistryHelper::onVillagerTrades);
        NeoForge.EVENT_BUS.addListener(NeoForgeGameplayRegistryHelper::onLootTableLoad);
    }

    /**
     * NeoForge fires the event for every loot table it loads, from vanilla, mods and data packs,
     * also for a table that a data pack replaces. It cannot tell a data pack table from a vanilla
     * one, so the pool goes into either. Each pool needs a name that is unique in its table, so the
     * name holds the nested table's id, and {@link #injectLoot} rejects a second injection of the
     * same nested table into the same target.
     */
    private static void onLootTableLoad(LootTableLoadEvent event) {
        for (Injection injection : INJECTIONS) {
            if (injection.target().equals(event.getKey())) {
                event.getTable().addPool(GameplayRegistryHelper.injectedPool(injection.nested(), injection.weight())
                        .name("orangesunshine:inject/" + injection.nested().identifier())
                        .build());
            }
        }
    }

    private static void onToolModification(BlockEvent.BlockToolModificationEvent event) {
        if (event.getItemAbility() != ItemAbilities.AXE_STRIP) {
            return;
        }
        Block stripped = STRIPPABLES.get(event.getState().getBlock());
        if (stripped != null) {
            event.setFinalState(stripped.withPropertiesOf(event.getState()));
        }
    }

    /** NeoForge fires the event for each profession whenever the server loads its data, with a fresh copy of the vanilla trades. */
    private static void onVillagerTrades(VillagerTradesEvent event) {
        for (Trades trades : TRADES) {
            if (trades.profession().equals(event.getType())) {
                List<VillagerTrades.ItemListing> listings = event.getTrades().get(trades.level());
                if (listings == null) {
                    listings = new ArrayList<>();
                    event.getTrades().put(trades.level(), listings);
                }
                listings.addAll(trades.listings());
            }
        }
    }

    @Override
    public void registerFuel(ItemLike item, int burnTicks) {
        // The neoforge:furnace_fuels data map holds the value (see the class comment).
    }

    @Override
    public void registerCompostable(ItemLike item, float chance) {
        // The neoforge:compostables data map holds the value (see the class comment).
    }

    /** Call it on the main thread: FireBlock keeps the odds in unsynchronized maps. */
    @Override
    public void registerFlammable(Block block, int igniteOdds, int burnOdds) {
        ((FireBlock) Blocks.FIRE).setFlammable(block, igniteOdds, burnOdds);
    }

    @Override
    public void registerStrippable(Block log, Block stripped) {
        STRIPPABLES.put(log, stripped);
    }

    @Override
    public void addVillagerTrades(ResourceKey<VillagerProfession> profession, int level, List<VillagerTrades.ItemListing> listings) {
        TRADES.add(new Trades(profession, level, List.copyOf(listings)));
    }

    @Override
    public void injectLoot(ResourceKey<LootTable> target, ResourceKey<LootTable> nested, float weight) {
        INJECTED.claim(target, nested);
        INJECTIONS.add(new Injection(target, nested, weight));
    }
}
