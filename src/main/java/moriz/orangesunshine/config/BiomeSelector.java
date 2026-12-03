package moriz.orangesunshine.config;

import java.util.HashSet;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.platform.WorldgenHelper.BiomeFilter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

public interface BiomeSelector {
    /**
     * Biomes with a base temperature below 0.15.
     */
    TagKey<Biome> COLD = tag("is_cold");
    /**
     * Biomes without precipitation.
     */
    TagKey<Biome> DRY = tag("is_dry");

    static TagKey<Biome> tag(String name) {
        return TagKey.create(Registries.BIOME, OrangeSunshine.id(name));
    }

    /**
     * Applies the config entries to a feature's built-in filter.
     * <ul>
     * <li>A biome id in {@code included} adds that biome.</li>
     * <li>A {@code #tag} in {@code included} is used if the built-in filter has no tag.</li>
     * <li>The first {@code #tag} in {@code excluded} removes the biomes in that tag.</li>
     * </ul>
     * A {@link BiomeFilter} holds one tag of each kind and no excluded biome ids.
     * Other entries are logged and ignored. Edit the feature's biome tag in a data pack instead.
     */
    static BiomeFilter compile(@Nullable String[] included, @Nullable String[] excluded, BiomeFilter inherent) {
        TagKey<Biome> includes = inherent.includes();
        TagKey<Biome> excludes = inherent.excludes();
        Set<ResourceKey<Biome>> explicitBiomes = new HashSet<>(inherent.explicitBiomes());

        if (included != null) {
            for (String selector : included) {
                if (!selector.startsWith("#")) {
                    explicitBiomes.add(ResourceKey.create(Registries.BIOME, Identifier.parse(selector)));
                } else if (includes == null) {
                    includes = parseTag(selector);
                } else {
                    ignored(selector, includes);
                }
            }
        }

        if (excluded != null) {
            for (String selector : excluded) {
                if (selector.startsWith("#") && excludes == null) {
                    excludes = parseTag(selector);
                } else {
                    ignored(selector, includes);
                }
            }
        }

        return new BiomeFilter(includes, excludes, explicitBiomes, inherent.overworldOnly());
    }

    private static TagKey<Biome> parseTag(String selector) {
        return TagKey.create(Registries.BIOME, Identifier.parse(selector.substring(1)));
    }

    private static void ignored(String selector, @Nullable TagKey<Biome> featureTag) {
        OrangeSunshine.LOGGER.warn("Ignoring biome config entry '{}'. Edit the biome tag {} in a data pack instead.",
                selector, featureTag == null ? "of this feature" : "#" + featureTag.location());
    }
}
