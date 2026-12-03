package moriz.orangesunshine.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import moriz.orangesunshine.platform.WorldgenHelper.BiomeFilter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

class BiomeSelectorTest {
    private static final BooleanSupplier OVERWORLD = () -> true;
    private static final BooleanSupplier NOT_OVERWORLD = () -> false;
    private static final BooleanSupplier UNUSED = () -> {
        throw new AssertionError("The overworld check is not needed for this biome");
    };

    private static final TagKey<Biome> BUILT_IN = tag("orangesunshine:has_feature/tilled_patch");
    private static final BiomeFilter BUILT_IN_FILTER = BiomeFilter.tag(BUILT_IN, true);

    private static ResourceKey<Biome> biome(String id) {
        return ResourceKey.create(Registries.BIOME, Identifier.parse(id));
    }

    private static TagKey<Biome> tag(String id) {
        return TagKey.create(Registries.BIOME, Identifier.parse(id));
    }

    @SafeVarargs
    private static Predicate<TagKey<Biome>> tags(TagKey<Biome>... tags) {
        return Set.of(tags)::contains;
    }

    @Test void missingEntriesKeepTheBuiltInFilter() {
        assertEquals(BUILT_IN_FILTER, BiomeSelector.compile(null, null, BUILT_IN_FILTER));
    }

    @Test void includedTagsAreKeptBesideTheBuiltInTag() {
        var filter = BiomeSelector.compile(
                new String[] {"#c:is_mushroom", "#minecraft:is_nether", "minecraft:the_void"}, null, BUILT_IN_FILTER);

        assertEquals(Set.of(BUILT_IN), filter.includeTags());
        assertEquals(Set.of(tag("c:is_mushroom"), tag("minecraft:is_nether")), filter.configTags());
        assertEquals(Set.of(biome("minecraft:the_void")), filter.configBiomes());
        assertTrue(filter.overworldOnly());
    }

    @Test void everyExcludedEntryIsKept() {
        var filter = BiomeSelector.compile(null,
                new String[] {"minecraft:plains", "minecraft:forest", "#minecraft:is_ocean", "#c:is_snowy"}, BUILT_IN_FILTER);

        assertEquals(Set.of(biome("minecraft:plains"), biome("minecraft:forest")), filter.excludeBiomes());
        assertEquals(Set.of(tag("minecraft:is_ocean"), tag("c:is_snowy")), filter.excludeTags());
    }

    @Test void configEntriesIgnoreOverworldOnly() {
        TagKey<Biome> nether = tag("minecraft:is_nether");
        var filter = BiomeSelector.compile(new String[] {"minecraft:nether_wastes", "#minecraft:is_nether"}, null, BUILT_IN_FILTER);

        assertTrue(filter.test(biome("minecraft:nether_wastes"), tags(), UNUSED));
        assertTrue(filter.test(biome("minecraft:crimson_forest"), tags(nether), UNUSED));
        assertFalse(filter.test(biome("othermod:ash_forest"), tags(BUILT_IN), NOT_OVERWORLD));
        assertTrue(filter.test(biome("minecraft:taiga"), tags(BUILT_IN), OVERWORLD));
    }

    @Test void oneExcludedBiomeRemovesOnlyThatBiome() {
        var filter = BiomeSelector.compile(null, new String[] {"minecraft:taiga"}, BUILT_IN_FILTER);

        assertFalse(filter.test(biome("minecraft:taiga"), tags(BUILT_IN), OVERWORLD));
        assertTrue(filter.test(biome("minecraft:snowy_plains"), tags(BUILT_IN), OVERWORLD));
    }

    @Test void severalIncludedBiomesMatchEachBiome() {
        var filter = BiomeSelector.compile(new String[] {"minecraft:desert", "minecraft:badlands"}, null,
                BiomeFilter.biomes(biome("minecraft:forest")));

        assertTrue(filter.test(biome("minecraft:desert"), tags(), OVERWORLD));
        assertTrue(filter.test(biome("minecraft:badlands"), tags(), OVERWORLD));
        assertTrue(filter.test(biome("minecraft:forest"), tags(), OVERWORLD));
        assertFalse(filter.test(biome("minecraft:plains"), tags(), OVERWORLD));
    }

    @Test void exclusionsAlsoRemoveConfigEntries() {
        TagKey<Biome> nether = tag("minecraft:is_nether");
        TagKey<Biome> hot = tag("c:is_hot");
        var filter = BiomeSelector.compile(new String[] {"#minecraft:is_nether"},
                new String[] {"minecraft:basalt_deltas", "#c:is_hot"}, BUILT_IN_FILTER);

        assertTrue(filter.test(biome("minecraft:soul_sand_valley"), tags(nether), UNUSED));
        assertFalse(filter.test(biome("minecraft:basalt_deltas"), tags(nether), UNUSED));
        assertFalse(filter.test(biome("minecraft:nether_wastes"), tags(nether, hot), UNUSED));
        assertFalse(filter.test(biome("minecraft:savanna"), tags(BUILT_IN, hot), UNUSED));
    }
}
