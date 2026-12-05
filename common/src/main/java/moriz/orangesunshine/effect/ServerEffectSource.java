package moriz.orangesunshine.effect;

import net.minecraft.server.level.ServerPlayer;

/** Supplies the effect intensities of a player on the server. Plan 3 implements it. */
public interface ServerEffectSource {
    boolean isActive(ServerPlayer player);

    void write(ServerPlayer player, EffectSink sink);
}
