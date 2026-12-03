package moriz.orangesunshine.platform;

import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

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
     * <ul>
     * <li>The built-in part is {@code includeTags} and {@code includeBiomes}.
     * With {@code overworldOnly}, a biome matches the built-in part only if it also generates in the overworld.</li>
     * <li>The config part is {@code configTags} and {@code configBiomes}. It ignores {@code overworldOnly}.</li>
     * <li>A biome in {@code excludeTags} or {@code excludeBiomes} never matches, also not through the config part.</li>
     * </ul>
     */
    record BiomeFilter(
            Set<TagKey<Biome>> includeTags,
            Set<TagKey<Biome>> excludeTags,
            Set<ResourceKey<Biome>> includeBiomes,
            Set<ResourceKey<Biome>> excludeBiomes,
            boolean overworldOnly,
            Set<TagKey<Biome>> configTags,
            Set<ResourceKey<Biome>> configBiomes
    ) {
        public BiomeFilter {
            includeTags = Set.copyOf(includeTags);
            excludeTags = Set.copyOf(excludeTags);
            includeBiomes = Set.copyOf(includeBiomes);
            excludeBiomes = Set.copyOf(excludeBiomes);
            configTags = Set.copyOf(configTags);
            configBiomes = Set.copyOf(configBiomes);
        }

        public static BiomeFilter tag(TagKey<Biome> includes, boolean overworldOnly) {
            return new BiomeFilter(Set.of(includes), Set.of(), Set.of(), Set.of(), overworldOnly, Set.of(), Set.of());
        }

        @SafeVarargs
        public static BiomeFilter biomes(ResourceKey<Biome>... biomes) {
            return new BiomeFilter(Set.of(), Set.of(), Set.of(biomes), Set.of(), false, Set.of(), Set.of());
        }

        /**
         * @param inOverworld is read only when the built-in part decides the result.
         */
        public boolean test(Holder<Biome> biome, BooleanSupplier inOverworld) {
            return test(biome.unwrapKey().orElse(null), biome::is, inOverworld);
        }

        /**
         * Tests a biome by its key and tags, so that the rules do not need a registry.
         */
        public boolean test(@Nullable ResourceKey<Biome> key, Predicate<TagKey<Biome>> hasTag, BooleanSupplier inOverworld) {
            if (matches(excludeTags, excludeBiomes, key, hasTag)) {
                return false;
            }
            if (matches(configTags, configBiomes, key, hasTag)) {
                return true;
            }
            return matches(includeTags, includeBiomes, key, hasTag) && (!overworldOnly || inOverworld.getAsBoolean());
        }

        private static boolean matches(Set<TagKey<Biome>> tags, Set<ResourceKey<Biome>> biomes,
                @Nullable ResourceKey<Biome> key, Predicate<TagKey<Biome>> hasTag) {
            return (key != null && biomes.contains(key)) || tags.stream().anyMatch(hasTag);
        }
    }
}
