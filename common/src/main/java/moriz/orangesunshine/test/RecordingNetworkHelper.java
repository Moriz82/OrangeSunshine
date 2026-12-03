package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import moriz.orangesunshine.platform.NetworkHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Test-only {@link NetworkHelper} decorator. GameTests install it with
 * {@code Services.overrideForTest(NetworkHelper.class, ...)} and restore the wrapped helper afterwards.
 *
 * <p>It forwards payload registration to the wrapped helper and records every send instead of
 * sending it: a GameTest mock player has no client, and NeoForge refuses a payload for a
 * connection that did not negotiate the channel.
 */
public final class RecordingNetworkHelper implements NetworkHelper {
    /** One recorded send. {@code toTrackingPlayers} is true for {@link #sendToTracking}. */
    public record Sent(Entity target, CustomPacketPayload payload, boolean toTrackingPlayers) {
    }

    private final NetworkHelper delegate;
    private final List<Sent> sent = new ArrayList<>();

    public RecordingNetworkHelper(NetworkHelper delegate) {
        this.delegate = delegate;
    }

    @Override
    public <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type,
            StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> clientHandler) {
        delegate.registerClientbound(type, codec, clientHandler);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        sent.add(new Sent(player, payload, false));
    }

    @Override
    public void sendToTracking(Entity entity, CustomPacketPayload payload) {
        sent.add(new Sent(entity, payload, true));
    }

    public List<Sent> sent() {
        return List.copyOf(sent);
    }

    /**
     * Returns the recorded payloads of {@code type} that reach {@code player}: those sent to the
     * player, and those sent to the players tracking the player (which include the player itself).
     */
    public <T extends CustomPacketPayload> List<T> sentTo(ServerPlayer player, Class<T> type) {
        return sent.stream()
                .filter(entry -> entry.target() == player)
                .map(Sent::payload)
                .filter(type::isInstance)
                .map(type::cast)
                .toList();
    }
}
