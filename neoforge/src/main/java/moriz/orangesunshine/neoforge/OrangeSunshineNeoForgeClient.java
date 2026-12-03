package moriz.orangesunshine.neoforge;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.PSClient;
import moriz.orangesunshine.client.render.DebugOverlay;
import moriz.orangesunshine.neoforge.platform.NeoForgeClientHelper;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * NeoForge client wiring. The registrations live in common ({@link PSClient#bootstrap()}) and reach
 * NeoForge through {@link NeoForgeClientHelper}, which replays them in the registration events.
 */
@Mod(value = OrangeSunshine.MOD_ID, dist = Dist.CLIENT)
public final class OrangeSunshineNeoForgeClient {
    private static KeyMapping debugMenuKey;

    public OrangeSunshineNeoForgeClient(IEventBus modEventBus) {
        NeoForgeClientHelper.register(modEventBus, PSClient::bootstrap);
        modEventBus.addListener(this::onClientSetup);
        modEventBus.addListener(this::onRegisterKeyMappings);

        NeoForge.EVENT_BUS.addListener(this::onClientTick);
    }

    /** Fires during the first resource reload, after every client registration event. */
    private void onClientSetup(FMLClientSetupEvent event) {
        OrangeSunshine.LOGGER.info("[OrangeSunshine] CLIENT_SMOKE_OK -- NeoForge client bootstrap finished (rendering, screens, shaders registered)");
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        debugMenuKey = new KeyMapping(
                "key.orangesunshine.debug",
                GLFW.GLFW_KEY_F7,
                KeyMapping.Category.register(OrangeSunshine.id("orangesunshine"))
        );
        event.register(debugMenuKey);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        if (debugMenuKey != null) {
            while (debugMenuKey.consumeClick()) {
                DebugOverlay.isEnabled = !DebugOverlay.isEnabled;
            }
        }
    }
}
