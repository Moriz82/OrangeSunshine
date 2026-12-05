package moriz.orangesunshine.fabric.platform;

import java.util.List;

import moriz.orangesunshine.platform.GameplayRegistryHelper;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistryEvents;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;

public final class FabricGameplayRegistryHelper implements GameplayRegistryHelper {
    private static final InjectedPairs INJECTED = new InjectedPairs();

    @Override
    public void registerFuel(ItemLike item, int burnTicks) {
        FuelRegistryEvents.BUILD.register((builder, context) -> builder.add(item, burnTicks));
    }

    @Override
    public void registerCompostable(ItemLike item, float chance) {
        CompostingChanceRegistry.INSTANCE.add(item, chance);
    }

    @Override
    public void registerFlammable(Block block, int igniteOdds, int burnOdds) {
        FlammableBlockRegistry.getDefaultInstance().add(block, igniteOdds, burnOdds);
    }

    @Override
    public void registerStrippable(Block log, Block stripped) {
        StrippableBlockRegistry.register(log, stripped);
    }

    @Override
    public void addVillagerTrades(ResourceKey<VillagerProfession> profession, int level, List<VillagerTrades.ItemListing> listings) {
        List<VillagerTrades.ItemListing> copy = List.copyOf(listings);
        TradeOfferHelper.registerVillagerOffers(profession, level, factories -> factories.addAll(copy));
    }

    /**
     * Ignores the table's source, like NeoForge's {@code LootTableLoadEvent}. A vanilla feature pack
     * (for example {@code trade_rebalance}, which replaces {@code chests/abandoned_mineshaft}) counts
     * as a data pack in Fabric's {@code LootTableSource}, and the GameTest server enables every pack.
     * A second injection of the same pair throws (see {@link InjectedPairs}).
     */
    @Override
    public void injectLoot(ResourceKey<LootTable> target, ResourceKey<LootTable> nested, float weight) {
        INJECTED.claim(target, nested);
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            if (key.equals(target)) {
                tableBuilder.withPool(GameplayRegistryHelper.injectedPool(nested, weight));
            }
        });
    }
}
