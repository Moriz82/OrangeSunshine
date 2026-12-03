package moriz.orangesunshine.platform;

import java.util.Map;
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
