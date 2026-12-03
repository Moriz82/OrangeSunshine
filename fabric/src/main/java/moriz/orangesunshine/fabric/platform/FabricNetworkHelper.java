package moriz.orangesunshine.fabric.platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import moriz.orangesunshine.platform.NetworkHelper;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Registers payload types with {@link PayloadTypeRegistry} on both sides and keeps the client
 * handlers until the client entrypoint registers them
 * ({@code moriz.orangesunshine.fabric.client.FabricClientNetworking}). The dedicated server never
 * touches the client networking API.
 */
public final class FabricNetworkHelper implements NetworkHelper {
    /** A payload type and its client handler. */
    public record Clientbound<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
    }

    private static final List<Clientbound<?>> CLIENTBOUND = new CopyOnWriteArrayList<>();
    private static volatile boolean receiversRegistered;

    @Override
    public <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type,
            StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> clientHandler) {
        if (receiversRegistered) {
            throw new IllegalStateException("Payload " + type.id() + " registered after the client receivers");
        }
        PayloadTypeRegistry.playS2C().register(type, codec);
        CLIENTBOUND.add(new Clientbound<>(type, clientHandler));
    }

    /** Returns the registered client handlers. Only the client entrypoint calls this, once. */
    public static List<Clientbound<?>> takeClientbound() {
        receiversRegistered = true;
        return List.copyOf(CLIENTBOUND);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void sendToTracking(Entity entity, CustomPacketPayload payload) {
        // PlayerLookup.tracking never contains the player itself, and is empty until the level tracks it.
        for (ServerPlayer player : PlayerLookup.tracking(entity)) {
            ServerPlayNetworking.send(player, payload);
        }
        if (entity instanceof ServerPlayer player) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
