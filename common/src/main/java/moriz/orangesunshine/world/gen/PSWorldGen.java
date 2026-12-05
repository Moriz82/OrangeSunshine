package moriz.orangesunshine.world.gen;

import java.util.List;
import java.util.Set;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.BiomeSelector;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.platform.WorldgenHelper;
import moriz.orangesunshine.platform.WorldgenHelper.BiomeFilter;
import moriz.orangesunshine.world.gen.structure.MutableStructurePool;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * The configured and placed features are data: {@code data/orangesunshine/worldgen/}.
 * This class adds the placed features to biomes.
 */
public class PSWorldGen {
    public static final TilledPatchFeature TILLED_PATCH_FEATURE = Registry.register(BuiltInRegistries.FEATURE, OrangeSunshine.id("tilled_patch"), new TilledPatchFeature());

    public static final ResourceKey<ConfiguredFeature<?, ?>> JUNIPER_TREE_CONFIG = createConfiguredFeature("juniper_tree");
    public static final ResourceKey<PlacedFeature> JUNIPER_TREE_PLACEMENT = createPlacement("juniper_tree_checked");
    public static final ResourceKey<PlacedFeature> PSYCH_ORE_PLACEMENT = createPlacement("psych_ore_placed");

    /** Every placed feature that {@link #bootstrap()} can add to biomes (whether the config enables it or not). */
    public static final List<ResourceKey<PlacedFeature>> ALL_PLACED = List.of(
            JUNIPER_TREE_PLACEMENT,
            tilledPatch("cannabis"),
            tilledPatch("hop"),
            tilledPatch("tobacco"),
            tilledPatch("coffea"),
            tilledPatch("coca"),
            tilledPatch("salvia"),
            tilledPatch("kratom"),
            patch("morning_glory"),
            patch("belladonna"),
            patch("jimsonweed"),
            patch("tomato"),
            patch("peyote"),
            patch("agave"),
            patch("ayahuasca"),
            patch("red_shrooms"),
            patch("brown_shrooms"),
            patch("san_pedro"),
            patch("mushroom_cubensis"),
            patch("kava"),
            PSYCH_ORE_PLACEMENT,
            ModPlacedFeatures.SULFUR_ORE_PLACED_KEY,
            ModPlacedFeatures.SALT_DEPOSIT_PLACED_KEY,
            ModPlacedFeatures.PYROLUSITE_PLACED_KEY,
            ModPlacedFeatures.PHOSPHORUS_PLACED_KEY);

    private static final TagKey<Biome> JUNIPER_TREE_BIOMES = BiomeSelector.tag("has_feature/juniper_tree");
    private static final TagKey<Biome> TILLED_PATCH_BIOMES = BiomeSelector.tag("has_feature/tilled_patch");
    private static final TagKey<Biome> PEYOTE_PATCH_BIOMES = BiomeSelector.tag("has_feature/peyote_patch");
    private static final TagKey<Biome> AGAVE_PATCH_BIOMES = BiomeSelector.tag("has_feature/agave_patch");
    private static final TagKey<Biome> AYAHUASCA_PATCH_BIOMES = BiomeSelector.tag("has_feature/ayahuasca_patch");
    private static final TagKey<Biome> SHROOMS_PATCH_BIOMES = BiomeSelector.tag("has_feature/shrooms_patch");
    private static final TagKey<Biome> SAN_PEDRO_PATCH_BIOMES = BiomeSelector.tag("has_feature/san_pedro_patch");
    private static final TagKey<Biome> MUSHROOM_CUBENSIS_PATCH_BIOMES = BiomeSelector.tag("has_feature/mushroom_cubensis_patch");
    private static final TagKey<Biome> KAVA_PATCH_BIOMES = BiomeSelector.tag("has_feature/kava_patch");
    /** Feature spec section 11 (L16): red and brown shrooms grow in every overworld biome but the jungle. */
    private static final BiomeFilter SHROOMS_FILTER = new BiomeFilter(Set.of(SHROOMS_PATCH_BIOMES), Set.of(BiomeTags.IS_JUNGLE),
            Set.of(), Set.of(), true, Set.of(), Set.of());

    public static ResourceKey<ConfiguredFeature<?, ?>> createConfiguredFeature(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, OrangeSunshine.id(name));
    }

    public static ResourceKey<PlacedFeature> createPlacement(String id) {
        return ResourceKey.create(Registries.PLACED_FEATURE, OrangeSunshine.id(id));
    }

    private static ResourceKey<PlacedFeature> tilledPatch(String id) {
        return createPlacement(id + "_tilled_patch_checked");
    }

    private static ResourceKey<PlacedFeature> patch(String id) {
        return createPlacement(id + "_patch_checked");
    }

    public static void bootstrap() {
        addFeatures(OrangeSunshine.getConfig().balancing.worldGeneration, Services.worldgen());

        MutableStructurePool.bootstrap();
    }

    /** Adds each placed feature that {@code genConf} enables to its biomes through {@code worldgen}. */
    public static void addFeatures(PSConfig.Balancing.Generation genConf, WorldgenHelper worldgen) {
        var features = new Features(worldgen);

        features.addVegetation(JUNIPER_TREE_PLACEMENT, BiomeFilter.tag(JUNIPER_TREE_BIOMES, true), genConf.juniper);

        features.registerTilledPatch("cannabis", genConf.cannabis);
        features.registerTilledPatch("hop", genConf.hop);
        features.registerTilledPatch("tobacco", genConf.tobacco);
        features.registerTilledPatch("coffea", genConf.coffea);
        features.registerTilledPatch("coca", genConf.coca);
        features.registerUnTilledPatch("morning_glory", BiomeFilter.biomes(
                Biomes.FLOWER_FOREST,
                Biomes.SUNFLOWER_PLAINS,
                Biomes.MEADOW,
                Biomes.LUSH_CAVES
        ), genConf.morningGlories);
        features.registerUnTilledPatch("belladonna", BiomeFilter.biomes(Biomes.DARK_FOREST), genConf.belladonna);
        features.registerUnTilledPatch("jimsonweed", BiomeFilter.biomes(Biomes.JUNGLE, Biomes.SPARSE_JUNGLE), genConf.jimsonweed);
        features.registerUnTilledPatch("tomato", BiomeFilter.biomes(Biomes.FOREST), genConf.tomato);
        features.registerUnTilledPatch("peyote", BiomeFilter.tag(PEYOTE_PATCH_BIOMES, true), genConf.peyote);
        features.registerUnTilledPatch("agave", BiomeFilter.tag(AGAVE_PATCH_BIOMES, true), genConf.agave);

        features.registerTilledPatch("salvia", genConf.salvia);
        features.registerTilledPatch("kratom", genConf.kratom);

        // Feature spec section 11: the restored L16 plants and the new mushroom_cubensis and kava patches.
        features.registerUnTilledPatch("ayahuasca", BiomeFilter.tag(AYAHUASCA_PATCH_BIOMES, true), genConf.ayahuasca);
        features.registerUnTilledPatch("red_shrooms", SHROOMS_FILTER, genConf.shrooms);
        features.registerUnTilledPatch("brown_shrooms", SHROOMS_FILTER, genConf.shrooms);
        features.registerUnTilledPatch("san_pedro", BiomeFilter.tag(SAN_PEDRO_PATCH_BIOMES, true), genConf.sanPedro);
        features.registerUnTilledPatch("mushroom_cubensis", BiomeFilter.tag(MUSHROOM_CUBENSIS_PATCH_BIOMES, true), genConf.mushroomCubensis);
        features.registerUnTilledPatch("kava", BiomeFilter.tag(KAVA_PATCH_BIOMES, true), genConf.kava);

        genConf.psychOre.ifEnabled(spawnableBiomes -> worldgen.addFeature(
                spawnableBiomes.createFilter(BiomeFilter.tag(BiomeTags.IS_OVERWORLD, true)),
                GenerationStep.Decoration.UNDERGROUND_ORES,
                PSYCH_ORE_PLACEMENT));
        ModOreGeneration.generateOres(worldgen);
    }

    /** Adds placed features through one {@link WorldgenHelper}. */
    private record Features(WorldgenHelper worldgen) {
        void addVegetation(ResourceKey<PlacedFeature> placement, BiomeFilter builtinFilter, PSConfig.Balancing.Generation.FeatureConfig config) {
            config.ifEnabled(spawnableBiomes -> worldgen.addFeature(
                    spawnableBiomes.createFilter(builtinFilter),
                    GenerationStep.Decoration.VEGETAL_DECORATION,
                    placement
            ));
        }

        void registerTilledPatch(String id, PSConfig.Balancing.Generation.FeatureConfig config) {
            addVegetation(tilledPatch(id), BiomeFilter.tag(TILLED_PATCH_BIOMES, true), config);
        }

        void registerUnTilledPatch(String id, BiomeFilter builtinFilter, PSConfig.Balancing.Generation.FeatureConfig config) {
            addVegetation(patch(id), builtinFilter, config);
        }
    }
}
