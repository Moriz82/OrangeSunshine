package moriz.orangesunshine.client;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.JsonConfig;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.client.render.DebugOverlay;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * Fabric client wiring. The registrations live in common ({@link PSClient#bootstrap()}) and reach
 * Fabric through {@link moriz.orangesunshine.fabric.platform.FabricClientHelper}.
 *
 * @author Sollace
 * @since 1 Jan 2023
 */
public class OrangeSunshineClient implements ClientModInitializer {
    private static KeyMapping debugMenuKey;

    public static JsonConfig.Loader<PSClientConfig> getConfigLoader() {
        return PSClientConfig.getConfigLoader();
    }

    public static PSClientConfig getConfig() {
        return PSClientConfig.getConfig();
    }

    @Override
    public void onInitializeClient() {
        PSClient.bootstrap();
        registerFluidRenderers();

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

    private static void registerFluidRenderers() {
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
}
