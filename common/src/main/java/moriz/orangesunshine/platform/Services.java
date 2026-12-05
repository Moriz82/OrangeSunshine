package moriz.orangesunshine.platform;

import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads the loader-specific implementations of the platform helpers.
 * Each loader module lists its implementations in {@code META-INF/services}.
 */
public final class Services {
    private static final Map<Class<?>, Object> INSTANCES = new ConcurrentHashMap<>();

    private Services() {
    }

    public static PlatformHelper platform() {
        return get(PlatformHelper.class);
    }

    public static EventHelper events() {
        return get(EventHelper.class);
    }

    public static WorldgenHelper worldgen() {
        return get(WorldgenHelper.class);
    }

    public static FluidContainerHelper fluidContainers() {
        return get(FluidContainerHelper.class);
    }

    public static NetworkHelper network() {
        return get(NetworkHelper.class);
    }

    public static GameplayRegistryHelper gameplay() {
        return get(GameplayRegistryHelper.class);
    }

    public static RegistryHelper registries() {
        return get(RegistryHelper.class);
    }

    /**
     * Client-only registrations. Call it only from client code that a client entrypoint reaches:
     * the implementations load client-only classes, so a dedicated server must never resolve it.
     */
    public static ClientHelper client() {
        return get(ClientHelper.class);
    }

    /**
     * Replaces the implementation of {@code type}. Only GameTests call this (for example to install
     * {@code moriz.orangesunshine.test.RecordingNetworkHelper}), and they restore the previous
     * implementation when they finish.
     */
    public static <T> void overrideForTest(Class<T> type, T impl) {
        INSTANCES.put(type, type.cast(Objects.requireNonNull(impl, "impl")));
    }

    private static <T> T get(Class<T> type) {
        return type.cast(INSTANCES.computeIfAbsent(type, Services::load));
    }

    /**
     * Uses the class loader that loaded this mod, not the thread context class loader,
     * so the lookup works from any thread on both loaders.
     */
    public static <T> T load(Class<T> type) {
        return ServiceLoader.load(type, Services.class.getClassLoader())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No implementation of " + type.getName()
                        + " found. Each loader module must list one in META-INF/services/" + type.getName()));
    }
}
