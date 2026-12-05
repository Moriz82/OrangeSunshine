package moriz.orangesunshine.network;

import moriz.orangesunshine.client.network.ClientPayloadHandlers;
import moriz.orangesunshine.platform.NetworkHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Server-to-client payloads ({@link MsgDrugProperties}, {@link MsgHallucinate},
 * {@link MsgSubstanceDefinitions}), sent through {@link Services#network()}.
 */
public final class Channel {
    private Channel() {
    }

    /**
     * Registers the payloads. Runs once during mod initialization on both sides.
     *
     * <p>The client handlers are lambdas, not method references: a method reference resolves
     * {@link ClientPayloadHandlers} when this method runs, and the dedicated server must not load
     * client classes. The lambda bodies run only on the client.
     */
    public static void bootstrap() {
        NetworkHelper network = Services.network();
        network.registerClientbound(MsgDrugProperties.TYPE, MsgDrugProperties.STREAM_CODEC,
                message -> ClientPayloadHandlers.onDrugProperties(message));
        network.registerClientbound(MsgHallucinate.TYPE, MsgHallucinate.STREAM_CODEC,
                message -> ClientPayloadHandlers.onHallucinate(message));
        network.registerClientbound(MsgSubstanceDefinitions.TYPE, MsgSubstanceDefinitions.STREAM_CODEC,
                message -> ClientPayloadHandlers.onSubstanceDefinitions(message));
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        Services.network().sendToPlayer(player, payload);
    }

    /** Sends to every player tracking the entity, and to the entity itself if it is a player. */
    public static void sendToTracking(Entity entity, CustomPacketPayload payload) {
        Services.network().sendToTracking(entity, payload);
    }
}
