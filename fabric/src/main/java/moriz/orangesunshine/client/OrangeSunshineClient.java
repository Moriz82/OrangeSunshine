package moriz.orangesunshine.client;

import java.util.Optional;
import java.util.function.Supplier;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.item.PSModelPredicates;
import moriz.orangesunshine.client.particle.PSParticleFactories;
import moriz.orangesunshine.client.screen.PSScreens;
import moriz.orangesunshine.client.render.shader.PSShaders;
import moriz.orangesunshine.client.render.shader.ShaderLoader;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.client.render.DebugOverlay;
import moriz.orangesunshine.client.render.PSRenderers;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * Fabric client wiring. The registration lists live in common
 * ({@link PSRenderers}, {@link PSParticleFactories}, {@link PSScreens}, {@link ShaderLoader}).
 *
 * @author Sollace
 * @since 1 Jan 2023
 */
public class OrangeSunshineClient implements ClientModInitializer {
    private static final Supplier<moriz.orangesunshine.config.JsonConfig.Loader<PSClientConfig>> CONFIG_LOADER =
            moriz.orangesunshine.config.JsonConfig.create("orangesunshine_client.json", PSClientConfig::new);

    private static KeyMapping debugMenuKey;

    public static moriz.orangesunshine.config.JsonConfig.Loader<PSClientConfig> getConfigLoader() {
        return CONFIG_LOADER.get();
    }

    public static PSClientConfig getConfig() {
        return getConfigLoader().getData();
    }

    @Override
    public void onInitializeClient() {
        // Wire the platform-agnostic config accessor to the Fabric config loader
        PSClientConfig.setConfigSupplier(OrangeSunshineClient::getConfig);
        OrangeSunshine.globalDrugProperties = () -> DrugProperties.of((Entity) Minecraft.getInstance().player);
        OrangeSunshine.crossHairTarget = () -> Optional.ofNullable(Minecraft.getInstance().hitResult);
        registerRenderers();
        OrangeSunshine.LOGGER.info("[OrangeSunshine] RENDERERS_OK");
        PSParticleFactories.entries().forEach(OrangeSunshineClient::registerParticle);
        OrangeSunshine.LOGGER.info("[OrangeSunshine] PARTICLES_OK");
        PSModelPredicates.bootstrap();
        PSScreens.entries().forEach(OrangeSunshineClient::registerScreen);
        PSShaders.bootstrap();
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new ShaderReloadListener());
        OrangeSunshine.LOGGER.info("[OrangeSunshine] SHADERS_OK");

        debugMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.orangesunshine.debug",
                GLFW.GLFW_KEY_F7,
                KeyMapping.Category.register(OrangeSunshine.id("orangesunshine"))
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (debugMenuKey.consumeClick()) {
                DebugOverlay.isEnabled = !DebugOverlay.isEnabled;
            }
        });

        OrangeSunshine.LOGGER.info("[OrangeSunshine] CLIENT_SMOKE_OK — client bootstrap finished (rendering, particles, shaders registered)");
    }

    private static void registerRenderers() {
        PSRenderers.entityRenderers().forEach(OrangeSunshineClient::registerEntityRenderer);
        PSRenderers.blockEntityRenderers().forEach(OrangeSunshineClient::registerBlockEntityRenderer);
        PSRenderers.blockRenderLayers().forEach(BlockRenderLayerMap::putBlock);

        SimpleFluid.all().forEach(fluid ->
                FluidRenderHandlerRegistry.INSTANCE.register(
                        fluid.getPhysical().getStandingFluid(),
                        fluid.getPhysical().getFlowingFluid(),
                        new SimpleFluidRenderHandler(
                                SimpleFluidRenderHandler.WATER_STILL,
                                SimpleFluidRenderHandler.WATER_FLOWING,
                                SimpleFluidRenderHandler.WATER_OVERLAY,
                                fluid.getColor(fluid.getDefaultStack())
                        )));
    }

    private static <T extends Entity> void registerEntityRenderer(PSRenderers.EntityRendererEntry<T> entry) {
        EntityRendererRegistry.register(entry.type(), entry.provider());
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
            PSRenderers.BlockEntityRendererEntry<T, S> entry) {
        BlockEntityRendererRegistry.register(entry.type(), entry.provider());
    }

    private static <T extends ParticleOptions> void registerParticle(PSParticleFactories.Entry<T> entry) {
        ParticleFactoryRegistry.getInstance().register(entry.type(), sprites -> entry.factory().apply(sprites));
    }

    private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerScreen(PSScreens.Entry<M, U> entry) {
        MenuScreens.<M, U>register(entry.type(), entry.constructor()::create);
    }

    private static final class ShaderReloadListener implements ResourceManagerReloadListener, IdentifiableResourceReloadListener {
        @Override
        public Identifier getFabricId() {
            return ShaderLoader.ID;
        }

        @Override
        public void onResourceManagerReload(ResourceManager manager) {
            ShaderLoader.POST_EFFECTS.onResourceManagerReload(manager);
        }
    }
}
