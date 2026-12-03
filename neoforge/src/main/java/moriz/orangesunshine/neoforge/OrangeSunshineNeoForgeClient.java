package moriz.orangesunshine.neoforge;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.PSClientConfig;
import moriz.orangesunshine.client.item.PSModelPredicates;
import moriz.orangesunshine.client.render.DebugOverlay;
import moriz.orangesunshine.client.particle.PSParticleFactories;
import moriz.orangesunshine.client.render.PSRenderers;
import moriz.orangesunshine.client.render.shader.PSShaders;
import moriz.orangesunshine.client.screen.PSScreens;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

@Mod(value = OrangeSunshine.MOD_ID, dist = Dist.CLIENT)
public final class OrangeSunshineNeoForgeClient {
    private static KeyMapping debugMenuKey;

    public OrangeSunshineNeoForgeClient(IEventBus modEventBus) {
        modEventBus.addListener(this::onClientSetup);
        modEventBus.addListener(this::onRegisterRenderers);
        modEventBus.addListener(this::onRegisterKeyMappings);
        modEventBus.addListener(this::onRegisterParticles);
        modEventBus.addListener(this::onRegisterMenuScreens);

        NeoForge.EVENT_BUS.addListener(this::onClientTick);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // Wire platform-agnostic config accessor using NeoForge config directory
            PSClientConfig.setConfigSupplier(NeoForgeConfigHolder::getConfig);

            // Wire drug properties and crosshair target suppliers
            OrangeSunshine.globalDrugProperties = () -> DrugProperties.of((net.minecraft.world.entity.Entity) Minecraft.getInstance().player);
            OrangeSunshine.crossHairTarget = () -> Optional.ofNullable(Minecraft.getInstance().hitResult);

            // Block render layers
            PSRenderers.blockRenderLayers().forEach(ItemBlockRenderTypes::setRenderLayer);
            OrangeSunshine.LOGGER.info("[OrangeSunshine] RENDERERS_OK");

            // Model predicates and shaders
            PSModelPredicates.bootstrap();
            PSShaders.bootstrap();
            OrangeSunshine.LOGGER.info("[OrangeSunshine] SHADERS_OK");

            // TODO: ShaderLoader.POST_EFFECTS reload listener needs a NeoForge-native
            // implementation (the Fabric version implements IdentifiableResourceReloadListener).
            // For now the post-effect shader pipeline will initialize with defaults.

            OrangeSunshine.LOGGER.info("[OrangeSunshine] CLIENT_SMOKE_OK -- NeoForge client bootstrap finished (rendering, screens, shaders registered)");
        });
    }

    /**
     * NeoForge-specific config loading. Uses FMLPaths.CONFIGDIR instead of
     * FabricLoader.getConfigDir() to locate the config file.
     */
    private static final class NeoForgeConfigHolder {
        private static final com.google.gson.Gson GSON = new com.google.gson.GsonBuilder()
                .setLenient().setPrettyPrinting().create();
        private static PSClientConfig config;

        static PSClientConfig getConfig() {
            if (config == null) {
                java.nio.file.Path path = FMLPaths.CONFIGDIR.get().resolve("orangesunshine_client.json");
                if (java.nio.file.Files.exists(path)) {
                    try (var reader = java.nio.file.Files.newBufferedReader(path)) {
                        config = GSON.fromJson(reader, PSClientConfig.class);
                    } catch (Exception e) {
                        OrangeSunshine.LOGGER.warn("[OrangeSunshine] Failed to read client config, using defaults", e);
                    }
                }
                if (config == null) {
                    config = new PSClientConfig();
                }
                // Write back (creates file if missing, normalizes format)
                try (var writer = java.nio.file.Files.newBufferedWriter(path)) {
                    GSON.toJson(config, writer);
                } catch (Exception e) {
                    OrangeSunshine.LOGGER.warn("[OrangeSunshine] Failed to save client config", e);
                }
            }
            return config;
        }
    }

    private void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        PSScreens.entries().forEach(entry -> registerScreen(event, entry));
    }

    private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerScreen(
            RegisterMenuScreensEvent event, PSScreens.Entry<M, U> entry) {
        event.<M, U>register(entry.type(), entry.constructor()::create);
    }

    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        PSRenderers.entityRenderers().forEach(entry -> registerEntityRenderer(event, entry));
        PSRenderers.blockEntityRenderers().forEach(entry -> registerBlockEntityRenderer(event, entry));
    }

    private static <T extends Entity> void registerEntityRenderer(
            EntityRenderersEvent.RegisterRenderers event, PSRenderers.EntityRendererEntry<T> entry) {
        event.registerEntityRenderer(entry.type(), entry.provider());
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
            EntityRenderersEvent.RegisterRenderers event, PSRenderers.BlockEntityRendererEntry<T, S> entry) {
        event.registerBlockEntityRenderer(entry.type(), entry.provider());
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        debugMenuKey = new KeyMapping(
                "key.orangesunshine.debug",
                GLFW.GLFW_KEY_F7,
                KeyMapping.Category.register(OrangeSunshine.id("orangesunshine"))
        );
        event.register(debugMenuKey);
    }

    private void onRegisterParticles(RegisterParticleProvidersEvent event) {
        PSParticleFactories.entries().forEach(entry -> registerParticle(event, entry));
        OrangeSunshine.LOGGER.info("[OrangeSunshine] PARTICLES_OK");
    }

    private static <T extends ParticleOptions> void registerParticle(
            RegisterParticleProvidersEvent event, PSParticleFactories.Entry<T> entry) {
        event.registerSpriteSet(entry.type(), sprites -> entry.factory().apply(sprites));
    }

    private void onClientTick(ClientTickEvent.Post event) {
        if (debugMenuKey != null) {
            while (debugMenuKey.consumeClick()) {
                DebugOverlay.isEnabled = !DebugOverlay.isEnabled;
            }
        }
    }
}
