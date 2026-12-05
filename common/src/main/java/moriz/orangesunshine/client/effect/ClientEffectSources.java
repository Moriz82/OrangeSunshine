package moriz.orangesunshine.client.effect;

import java.util.Objects;
import moriz.orangesunshine.effect.EffectSink;
import net.minecraft.client.player.AbstractClientPlayer;

/** Holder for the client effect source. The default source is never active. */
public final class ClientEffectSources {
    private static final ClientEffectSource NONE = new ClientEffectSource() {
        @Override
        public boolean isActive(AbstractClientPlayer player) {
            return false;
        }

        @Override
        public void write(AbstractClientPlayer player, float partialTick, EffectSink sink) {
        }
    };

    private static volatile ClientEffectSource source = NONE;

    private ClientEffectSources() {
    }

    public static ClientEffectSource get() {
        return source;
    }

    public static void set(ClientEffectSource value) {
        source = Objects.requireNonNull(value, "source");
    }
}
