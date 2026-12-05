package moriz.orangesunshine.neoforge.platform;

import moriz.orangesunshine.platform.RegistryHelper;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/**
 * Uses NeoForge's {@code Registry#addAlias} ({@code IRegistryExtension}). NeoForge resolves an
 * alias in {@code get} and {@code getValue} (not in {@code containsKey}) and sends the aliases
 * to clients with the registry snapshot.
 */
public final class NeoForgeRegistryHelper implements RegistryHelper {
    @Override
    public <T> void addAlias(Registry<T> registry, Identifier from, Identifier to) {
        registry.addAlias(from, to);
    }
}
