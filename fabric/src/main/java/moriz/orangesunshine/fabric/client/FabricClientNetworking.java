package moriz.orangesunshine.fabric.client;

import moriz.orangesunshine.fabric.platform.FabricNetworkHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Registers a {@link ClientPlayNetworking} receiver for every payload that
 * {@code Channel.bootstrap()} registered. Called from the client entrypoint, after the main
 * entrypoint has run.
 */
public final class FabricClientNetworking {
    private FabricClientNetworking() {
    }

    public static void registerReceivers() {
        FabricNetworkHelper.takeClientbound().forEach(FabricClientNetworking::registerReceiver);
    }

    private static <T extends CustomPacketPayload> void registerReceiver(FabricNetworkHelper.Clientbound<T> clientbound) {
        // Fabric calls play payload handlers on the client thread.
        ClientPlayNetworking.registerGlobalReceiver(clientbound.type(), (payload, context) -> clientbound.handler().accept(payload));
    }
}
