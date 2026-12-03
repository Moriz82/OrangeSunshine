package moriz.orangesunshine.platform;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public interface WorldgenHelper {
    /**
     * Adds a placed feature to every biome that the filter selects.
     */
    void addFeature(BiomeFilter filter, GenerationStep.Decoration step, ResourceKey<PlacedFeature> feature);

    /**
     * Selects biomes without loader API.
     * A biome matches when it is in {@code includes} or in {@code explicitBiomes},
     * and it is not in {@code excludes}.
     * With {@code overworldOnly}, the biome must also generate in the overworld.
     * A filter with no {@code includes} tag and no explicit biomes matches nothing.
     */
    record BiomeFilter(
            @Nullable TagKey<Biome> includes,
            @Nullable TagKey<Biome> excludes,
            Set<ResourceKey<Biome>> explicitBiomes,
            boolean overworldOnly
    ) {
        public BiomeFilter {
            explicitBiomes = Set.copyOf(explicitBiomes);
        }

        public static BiomeFilter tag(TagKey<Biome> includes, boolean overworldOnly) {
            return new BiomeFilter(includes, null, Set.of(), overworldOnly);
        }

        @SafeVarargs
        public static BiomeFilter biomes(ResourceKey<Biome>... biomes) {
            return new BiomeFilter(null, null, Set.of(biomes), false);
        }

        public boolean test(Holder<Biome> biome, boolean inOverworld) {
            if (overworldOnly && !inOverworld) {
                return false;
            }
            if (excludes != null && biome.is(excludes)) {
                return false;
            }
            return (includes != null && biome.is(includes))
                    || biome.unwrapKey().filter(explicitBiomes::contains).isPresent();
        }
    }
}
