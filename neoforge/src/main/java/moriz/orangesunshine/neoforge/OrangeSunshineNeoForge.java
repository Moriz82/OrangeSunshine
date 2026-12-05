package moriz.orangesunshine.neoforge;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameRules;
import moriz.orangesunshine.PSGameplay;
import moriz.orangesunshine.PSTags;
import moriz.orangesunshine.advancement.PSCriteria;
import moriz.orangesunshine.command.PSCommands;
import moriz.orangesunshine.effect.EffectSources;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.network.Channel;
import moriz.orangesunshine.neoforge.platform.NeoForgeGameplayRegistryHelper;
import moriz.orangesunshine.neoforge.platform.NeoForgeNetworkHelper;
import moriz.orangesunshine.neoforge.platform.NeoForgePlatformHelper;
import moriz.orangesunshine.particle.PSParticles;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.recipe.PSRecipes;
import moriz.orangesunshine.registry.PSAliases;
import moriz.orangesunshine.screen.PSScreenHandlers;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.effect.SubstanceServerSource;
import moriz.orangesunshine.world.gen.PSWorldGen;
import moriz.orangesunshine.PSSounds;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(OrangeSunshine.MOD_ID)
public final class OrangeSunshineNeoForge {
    public OrangeSunshineNeoForge(IEventBus modEventBus) {
        // Registration happens via @EventBusSubscriber in EarlyRegistration class
        modEventBus.addListener(this::onCommonSetup);
        NeoForgeNetworkHelper.register(modEventBus);
        NeoForgePlatformHelper.register(modEventBus);
        NeoForgeGameplayRegistryHelper.register();
        // NeoForge aliases need no unfrozen registry. The frozen registry snapshot keeps them.
        PSAliases.register(Services.registries());
        // GameTests register in their own dev-only entrypoint, NeoForgeGameTests.
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        OrangeSunshine.LOGGER.info("Initializing Orange Sunshine on NeoForge");
        PSTags.bootstrap();
        Channel.bootstrap();
        SubstanceManager.bootstrap();
        EffectSources.setServer(new SubstanceServerSource());
        DrugProperties.bootstrap();
        PSCriteria.bootstrap();
        PSWorldGen.bootstrap();
        PSCommands.bootstrap();
        // NeoForgeGameplayRegistryHelper changes FireBlock's maps, which are not thread-safe.
        event.enqueueWork(PSGameplay::bootstrap);
    }
}
