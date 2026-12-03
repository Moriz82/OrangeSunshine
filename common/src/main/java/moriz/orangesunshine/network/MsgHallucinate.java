package moriz.orangesunshine.network;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server to client: start the hallucination {@code hallucinationId} for a player entity,
 * optionally at a position.
 */
public record MsgHallucinate(int entityId, Identifier hallucinationId, Optional<BlockPos> position) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MsgHallucinate> TYPE =
            new CustomPacketPayload.Type<>(OrangeSunshine.id("hallucinate"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MsgHallucinate> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MsgHallucinate::entityId,
            Identifier.STREAM_CODEC, MsgHallucinate::hallucinationId,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MsgHallucinate::position,
            MsgHallucinate::new);

    /** A payload with fixed values in every field, for the codec GameTest. */
    public static MsgHallucinate sample() {
        return new MsgHallucinate(42, OrangeSunshine.id("sample_hallucination"), Optional.of(new BlockPos(1, -2, 3)));
    }

    @Override
    public Type<MsgHallucinate> type() {
        return TYPE;
    }
}
