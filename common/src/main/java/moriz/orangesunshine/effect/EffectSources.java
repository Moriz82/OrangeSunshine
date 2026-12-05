package moriz.orangesunshine.effect;

import java.util.Objects;
import moriz.orangesunshine.effect.legacy.LegacyServerSource;

/** Holder for the server effect source. The default is the legacy bridge until Plan 3 installs its source. */
public final class EffectSources {
    private static final ServerEffectSource LEGACY = new LegacyServerSource();

    private static volatile ServerEffectSource server = LEGACY;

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
        server = source == null ? LEGACY : source;
    }
}
