package moriz.orangesunshine.client.effect;

import java.util.Objects;

/** Holder for the client effect source. The default is the legacy bridge until Plan 3 installs its source. */
public final class ClientEffectSources {
    private static volatile ClientEffectSource source = LegacyClientSource.INSTANCE;

    private ClientEffectSources() {
    }

    public static ClientEffectSource get() {
        return source;
    }

    public static void set(ClientEffectSource value) {
        source = Objects.requireNonNull(value, "source");
    }
}
