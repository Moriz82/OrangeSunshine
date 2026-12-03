package moriz.orangesunshine.neoforge.platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import moriz.orangesunshine.platform.NetworkHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers payloads through {@link RegisterPayloadHandlersEvent} and sends them with
 * {@link PacketDistributor}. {@code Channel.bootstrap()} runs during common setup, which NeoForge
 * finishes before it fires the payload event.
 */
public final class NeoForgeNetworkHelper implements NetworkHelper {
    /** The payload protocol version. Change it when a payload's wire format changes. */
    private static final String PROTOCOL_VERSION = "1";

    private static final List<Clientbound<?>> CLIENTBOUND = new CopyOnWriteArrayList<>();
    private static volatile boolean registered;

    /** Called from the {@code @Mod} constructor. */
    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(NeoForgeNetworkHelper::onRegisterPayloadHandlers);
    }

    private static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        // Handlers run on the network thread and defer the client work to the client thread.
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION).executesOn(HandlerThread.NETWORK);
        CLIENTBOUND.forEach(clientbound -> clientbound.register(registrar));
        registered = true;
    }

    @Override
    public <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type,
            StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> clientHandler) {
        if (registered) {
            throw new IllegalStateException("Payload " + type.id() + " registered after RegisterPayloadHandlersEvent");
        }
        CLIENTBOUND.add(new Clientbound<>(type, codec, clientHandler));
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public void sendToTracking(Entity entity, CustomPacketPayload payload) {
        // Not sendToPlayersTrackingEntityAndSelf: it skips the player itself until the level tracks it.
        PacketDistributor.sendToPlayersTrackingEntity(entity, payload);
        if (entity instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private record Clientbound<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type,
            StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> handler) {
        void register(PayloadRegistrar registrar) {
            // The handler is invoked only on the client. enqueueWork moves it to the client thread.
            registrar.playToClient(type, codec, (payload, context) -> context.enqueueWork(() -> handler.accept(payload)));
        }
    }
}
