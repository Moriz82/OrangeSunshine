package moriz.orangesunshine.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/**
 * Registry aliases through the loader. An alias is an old id that resolves to the entry registered
 * under another id, so worlds, commands and data that name the old id get the current entry
 * (for example in {@code Registry#getValue}, {@code Registry#get} and the registry codecs).
 */
public interface RegistryHelper {
    /**
     * Makes {@code from} resolve to the entry registered as {@code to} in {@code registry}. Call it
     * during mod initialization, while the registry is not frozen. Nothing may be registered under
     * {@code from}. {@code to} may be registered later.
     */
    <T> void addAlias(Registry<T> registry, Identifier from, Identifier to);
}
