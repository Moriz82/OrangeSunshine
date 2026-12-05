package moriz.orangesunshine.network;

import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.substance.Substance;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: every substance definition of the server, sent when a player joins and after a
 * data pack reload. The client builds its own index from it.
 */
public record MsgSubstanceDefinitions(List<Substance> substances) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MsgSubstanceDefinitions> TYPE =
            new CustomPacketPayload.Type<>(OrangeSunshine.id("substance_definitions"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MsgSubstanceDefinitions> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(Substance.CODEC)
                    .apply(ByteBufCodecs.list())
                    .map(MsgSubstanceDefinitions::new, MsgSubstanceDefinitions::substances);

    public MsgSubstanceDefinitions {
        substances = List.copyOf(substances);
    }

    @Override
    public Type<MsgSubstanceDefinitions> type() {
        return TYPE;
    }
}
