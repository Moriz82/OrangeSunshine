package moriz.orangesunshine.neoforge;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameRules;
import moriz.orangesunshine.advancement.DrinkPredicate;
import moriz.orangesunshine.advancement.PSCriteria;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItemGroups;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.neoforge.platform.NeoForgeFluidTypes;
import moriz.orangesunshine.neoforge.platform.NeoForgeWorldgenHelper;
import moriz.orangesunshine.particle.PSParticles;
import moriz.orangesunshine.recipe.PSRecipes;
import moriz.orangesunshine.screen.PSScreenHandlers;
import moriz.orangesunshine.PSSounds;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "orangesunshine")
public class EarlyRegistration {
    private static boolean gameRulesRegistered;
    
    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        // This fires BEFORE mod construction, allowing us to register before freezing
        if (!gameRulesRegistered) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Game rules");
            PSGameRules.bootstrap();
            gameRulesRegistered = true;
        }
        if (event.getRegistryKey().equals(Registries.BLOCK)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Blocks");
            PSBlocks.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.ITEM)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Items");
            PSItems.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.DATA_COMPONENT_TYPE)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Data components");
            PSDataComponents.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.FLUID)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Fluids");
            PSFluids.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.ENTITY_TYPE)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Entities");
            PSEntities.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.PARTICLE_TYPE)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Particles");
            PSParticles.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.RECIPE_SERIALIZER)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Recipes");
            PSRecipes.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.MENU)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Screen handlers");
            PSScreenHandlers.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.SOUND_EVENT)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Sounds");
            PSSounds.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.TRIGGER_TYPE)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Advancement triggers");
            PSCriteria.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.DATA_COMPONENT_PREDICATE_TYPE)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Item sub-predicates");
            DrinkPredicate.bootstrap();
        } else if (event.getRegistryKey().equals(Registries.CREATIVE_MODE_TAB)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Creative tabs");
            PSItemGroups.bootstrap();
        } else if (event.getRegistryKey().equals(NeoForgeRegistries.Keys.FLUID_TYPES)) {
            OrangeSunshine.LOGGER.info("NeoForge early registration: Fluid types");
            NeoForgeFluidTypes.register(event);
        } else if (event.getRegistryKey().equals(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS)) {
            event.register(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, OrangeSunshine.id("add_features_filtered"),
                    () -> NeoForgeWorldgenHelper.FilteredFeaturesModifier.CODEC);
        }
    }
}
