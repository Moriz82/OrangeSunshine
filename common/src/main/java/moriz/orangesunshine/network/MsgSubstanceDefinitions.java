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
 * data pack reload, with the FS 3.2 timing of the server's config ({@code timeScale}, clamped, and
 * {@code minActiveTicks}) and its FS 13 breakthrough switch ({@code breakthroughs}, owner decision
 * P4-R6). The client builds its own index from it and ticks its copy of each player's substance
 * state with that timing, so its phases match the server's, and evaluates breakthroughs only when
 * the server allows them.
 */
public record MsgSubstanceDefinitions(List<Substance> substances, float timeScale, int minActiveTicks, boolean breakthroughs)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MsgSubstanceDefinitions> TYPE =
            new CustomPacketPayload.Type<>(OrangeSunshine.id("substance_definitions"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MsgSubstanceDefinitions> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodecWithRegistries(Substance.CODEC).apply(ByteBufCodecs.list()), MsgSubstanceDefinitions::substances,
            ByteBufCodecs.FLOAT, MsgSubstanceDefinitions::timeScale,
            ByteBufCodecs.VAR_INT, MsgSubstanceDefinitions::minActiveTicks,
            ByteBufCodecs.BOOL, MsgSubstanceDefinitions::breakthroughs,
            MsgSubstanceDefinitions::new);

    public MsgSubstanceDefinitions {
        substances = List.copyOf(substances);
    }

    @Override
    public Type<MsgSubstanceDefinitions> type() {
        return TYPE;
    }
}
