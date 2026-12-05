package moriz.orangesunshine.effect;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/** Holder for the server effect source. The default source is never active. */
public final class EffectSources {
    private static final ServerEffectSource NONE = new ServerEffectSource() {
        @Override
        public boolean isActive(ServerPlayer player) {
            return false;
        }

        @Override
        public void write(ServerPlayer player, EffectSink sink) {
        }
    };

    private static volatile ServerEffectSource server = NONE;

    private EffectSources() {
    }

    public static ServerEffectSource server() {
        return server;
    }

    public static void setServer(ServerEffectSource source) {
        server = Objects.requireNonNull(source, "source");
    }

    /** Test hook. Passing null restores the default source. */
    public static void overrideForTest(ServerEffectSource source) {
        server = source == null ? NONE : source;
    }
}
