package moriz.orangesunshine.fabric.platform;

import java.util.List;

import moriz.orangesunshine.platform.GameplayRegistryHelper;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistryEvents;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

public final class FabricGameplayRegistryHelper implements GameplayRegistryHelper {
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
}
