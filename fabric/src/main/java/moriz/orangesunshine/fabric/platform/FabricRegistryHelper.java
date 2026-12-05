package moriz.orangesunshine.fabric.platform;

import moriz.orangesunshine.platform.RegistryHelper;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/**
 * Uses the registry aliases of Fabric API ({@code FabricRegistry#addAlias}, interface-injected
 * into {@link Registry} by {@code fabric-registry-sync-v0}). Its {@code MappedRegistry} mixin
 * resolves an alias in {@code get}, {@code getValue} and {@code containsKey}. It logs a warning
 * when the target is not registered yet.
 */
public final class FabricRegistryHelper implements RegistryHelper {
    @Override
    public <T> void addAlias(Registry<T> registry, Identifier from, Identifier to) {
        registry.addAlias(from, to);
    }
}
