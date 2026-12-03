package moriz.orangesunshine.platform;

import java.util.function.Consumer;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Sends vanilla {@link CustomPacketPayload}s from the server to clients through the loader's
 * networking API.
 */
public interface NetworkHelper {
    /**
     * Registers a server-to-client payload for the play phase. Call it during mod initialization,
     * on both sides, before the loader closes payload registration.
     *
     * @param clientHandler runs on the client thread when the payload arrives. The loader calls it
     *        only on the client, so it may use client-only classes, but its creation must not
     *        load them (use a lambda, not a method reference to a client-only class).
     */
    <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type,
            StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> clientHandler);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /**
     * Sends the payload to every player tracking the entity, and to the entity itself if it is a
     * player (also before its level tracks it, for example during the join event).
     */
    void sendToTracking(Entity entity, CustomPacketPayload payload);
}
