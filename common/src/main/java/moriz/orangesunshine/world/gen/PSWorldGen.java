/*
 *  Copyright (c) 2014, Lukas Tenbrink.
 *  * http://lukas.axxim.net
 */

package moriz.orangesunshine.world.gen;

import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.BiomeSelector;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.platform.WorldgenHelper.BiomeFilter;
import moriz.orangesunshine.world.gen.structure.MutableStructurePool;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Created by lukas on 25.04.14.
 * Updated by Sollace on 16 Jan 2023
 *
 * The configured and placed features are data: {@code data/orangesunshine/worldgen/}.
 * This class adds the placed features to biomes.
 */
public class PSWorldGen {
    public static final TilledPatchFeature TILLED_PATCH_FEATURE = Registry.register(BuiltInRegistries.FEATURE, OrangeSunshine.id("tilled_patch"), new TilledPatchFeature());

    public static final ResourceKey<ConfiguredFeature<?, ?>> JUNIPER_TREE_CONFIG = createConfiguredFeature("juniper_tree");
    public static final ResourceKey<PlacedFeature> JUNIPER_TREE_PLACEMENT = createPlacement("juniper_tree_checked");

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
            ModPlacedFeatures.SULFUR_ORE_PLACED_KEY,
            ModPlacedFeatures.SALT_DEPOSIT_PLACED_KEY,
            ModPlacedFeatures.PYROLUSITE_PLACED_KEY,
            ModPlacedFeatures.PHOSPHORUS_PLACED_KEY);

    private static final TagKey<Biome> JUNIPER_TREE_BIOMES = BiomeSelector.tag("has_feature/juniper_tree");
    private static final TagKey<Biome> TILLED_PATCH_BIOMES = BiomeSelector.tag("has_feature/tilled_patch");
    private static final TagKey<Biome> PEYOTE_PATCH_BIOMES = BiomeSelector.tag("has_feature/peyote_patch");
    private static final TagKey<Biome> AGAVE_PATCH_BIOMES = BiomeSelector.tag("has_feature/agave_patch");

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

    private static void addVegetation(ResourceKey<PlacedFeature> placement, BiomeFilter builtinFilter, PSConfig.Balancing.Generation.FeatureConfig config) {
        config.ifEnabled(spawnableBiomes -> {
            Services.worldgen().addFeature(
                    spawnableBiomes.createFilter(builtinFilter),
                    GenerationStep.Decoration.VEGETAL_DECORATION,
                    placement
            );
        });
    }

    private static void registerTilledPatch(String id, PSConfig.Balancing.Generation.FeatureConfig config) {
        addVegetation(tilledPatch(id), BiomeFilter.tag(TILLED_PATCH_BIOMES, true), config);
    }

    private static void registerUnTilledPatch(String id, BiomeFilter builtinFilter, PSConfig.Balancing.Generation.FeatureConfig config) {
        addVegetation(patch(id), builtinFilter, config);
    }

    public static void bootstrap() {
        var genConf = OrangeSunshine.getConfig().balancing.worldGeneration;

        addVegetation(JUNIPER_TREE_PLACEMENT, BiomeFilter.tag(JUNIPER_TREE_BIOMES, true), genConf.juniper);

        registerTilledPatch("cannabis", genConf.cannabis);
        registerTilledPatch("hop", genConf.hop);
        registerTilledPatch("tobacco", genConf.tobacco);
        registerTilledPatch("coffea", genConf.coffea);
        registerTilledPatch("coca", genConf.coca);
        registerUnTilledPatch("morning_glory", BiomeFilter.biomes(
                Biomes.FLOWER_FOREST,
                Biomes.SUNFLOWER_PLAINS,
                Biomes.MEADOW,
                Biomes.LUSH_CAVES
        ), genConf.morningGlories);
        registerUnTilledPatch("belladonna", BiomeFilter.biomes(Biomes.DARK_FOREST), genConf.belladonna);
        registerUnTilledPatch("jimsonweed", BiomeFilter.biomes(Biomes.JUNGLE, Biomes.SPARSE_JUNGLE), genConf.jimsonweed);
        registerUnTilledPatch("tomato", BiomeFilter.biomes(Biomes.FOREST), genConf.tomato);
        registerUnTilledPatch("peyote", BiomeFilter.tag(PEYOTE_PATCH_BIOMES, true), genConf.peyote);
        registerUnTilledPatch("agave", BiomeFilter.tag(AGAVE_PATCH_BIOMES, true), genConf.agave);

        registerTilledPatch("salvia", genConf.salvia);
        registerTilledPatch("kratom", genConf.kratom);

        ModOreGeneration.generateOres();

        MutableStructurePool.bootstrap();
    }
}
