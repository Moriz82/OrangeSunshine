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
     * Adds the config entries to a feature's built-in filter.
     * Each entry is a biome id or a {@code #tag}.
     * <ul>
     * <li>Every {@code included} entry adds biomes. They generate the feature also outside the overworld.</li>
     * <li>Every {@code excluded} entry removes biomes, also biomes of the built-in filter.</li>
     * </ul>
     */
    static BiomeFilter compile(@Nullable String[] included, @Nullable String[] excluded, BiomeFilter inherent) {
        Set<TagKey<Biome>> configTags = new HashSet<>(inherent.configTags());
        Set<ResourceKey<Biome>> configBiomes = new HashSet<>(inherent.configBiomes());
        Set<TagKey<Biome>> excludeTags = new HashSet<>(inherent.excludeTags());
        Set<ResourceKey<Biome>> excludeBiomes = new HashSet<>(inherent.excludeBiomes());

        parse(included, configTags, configBiomes);
        parse(excluded, excludeTags, excludeBiomes);

        return new BiomeFilter(
                inherent.includeTags(), excludeTags,
                inherent.includeBiomes(), excludeBiomes,
                inherent.overworldOnly(),
                configTags, configBiomes
        );
    }

    private static void parse(@Nullable String[] selectors, Set<TagKey<Biome>> tags, Set<ResourceKey<Biome>> biomes) {
        if (selectors == null) {
            return;
        }
        for (String selector : selectors) {
            boolean isTag = selector != null && selector.startsWith("#");
            Identifier id = selector == null ? null : Identifier.tryParse(isTag ? selector.substring(1) : selector);
            if (id == null) {
                OrangeSunshine.LOGGER.warn("Skipping biome config entry '{}': not a valid {}", selector, isTag ? "tag id" : "biome id");
            } else if (isTag) {
                tags.add(TagKey.create(Registries.BIOME, id));
            } else {
                biomes.add(ResourceKey.create(Registries.BIOME, id));
            }
        }
    }
}
