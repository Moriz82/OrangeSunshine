package moriz.orangesunshine.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.OrangeSunshineClient;
import moriz.orangesunshine.client.PSClientConfig;
import moriz.orangesunshine.fabric.client.DrugDebugHud;
import moriz.orangesunshine.fabric.client.FabricClientNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

public final class OrangeSunshineFabricClient implements ClientModInitializer {

    private static KeyMapping drugDebugKey;

    @Override
    public void onInitializeClient() {
        FabricClientNetworking.registerReceivers();
        OrangeSunshine.LOGGER.info("[OrangeSunshine] S2C_RECEIVERS_REGISTERED");
        new OrangeSunshineClient().onInitializeClient();

        // Auto-enable verbose debug logging in dev/runClient environment
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            PSClientConfig visual = OrangeSunshineClient.getConfig();
            visual.visual.visualDebugLogging = true;
            OrangeSunshine.LOGGER.info("[OrangeSunshine] DEV env — visualDebugLogging forced ON");
        }

        // Drug debug HUD. Unbound by default: F7 is already the key.orangesunshine.debug key.
        drugDebugKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.orangesunshine.drug_debug",
                InputConstants.UNKNOWN.getValue(),
                KeyMapping.Category.MISC
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (drugDebugKey.consumeClick()) {
                DrugDebugHud.toggle();
                OrangeSunshine.LOGGER.info("[OrangeSunshine] Drug debug HUD: {}", DrugDebugHud.isVisible() ? "ON" : "OFF");
            }
        });
        HudRenderCallback.EVENT.register((guiGraphics, deltaTick) -> DrugDebugHud.render(guiGraphics, net.minecraft.client.Minecraft.getInstance()));
        // Item tints: client/item/PSItemTintSources (common), registered by PSClient.bootstrap().
    }
}
