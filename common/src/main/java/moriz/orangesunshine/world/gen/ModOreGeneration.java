package moriz.orangesunshine.world.gen;

import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.platform.WorldgenHelper.BiomeFilter;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.GenerationStep;

/**
 * The ore features are data: {@code data/orangesunshine/worldgen/}.
 */
public class ModOreGeneration {
    public static void generateOres() {
        var overworld = BiomeFilter.tag(BiomeTags.IS_OVERWORLD, true);
        var step = GenerationStep.Decoration.UNDERGROUND_ORES;

        Services.worldgen().addFeature(overworld, step, ModPlacedFeatures.SULFUR_ORE_PLACED_KEY);
        Services.worldgen().addFeature(overworld, step, ModPlacedFeatures.SALT_DEPOSIT_PLACED_KEY);
        Services.worldgen().addFeature(overworld, step, ModPlacedFeatures.PYROLUSITE_PLACED_KEY);
        Services.worldgen().addFeature(overworld, step, ModPlacedFeatures.PHOSPHORUS_PLACED_KEY);
    }
}
