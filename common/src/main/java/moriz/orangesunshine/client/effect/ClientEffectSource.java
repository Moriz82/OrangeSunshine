package moriz.orangesunshine.client.effect;

import moriz.orangesunshine.effect.EffectSink;
import net.minecraft.client.player.AbstractClientPlayer;

/** Supplies the effect intensities of a player on the client. Plan 3 implements it. */
public interface ClientEffectSource {
    boolean isActive(AbstractClientPlayer player);

    /**
     * Writes the intensities at {@code partialTick} (the interpolation value, 0 to 1). It runs once per frame for
     * the local player, so for the local player it must not allocate.
     */
    void write(AbstractClientPlayer player, float partialTick, EffectSink sink);
}
