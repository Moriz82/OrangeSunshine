package moriz.orangesunshine.fabric.platform;

import moriz.orangesunshine.platform.WorldgenHelper;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public final class FabricWorldgenHelper implements WorldgenHelper {
    @Override
    public void addFeature(BiomeFilter filter, GenerationStep.Decoration step, ResourceKey<PlacedFeature> feature) {
        BiomeModifications.addFeature(
                context -> filter.test(context.getBiomeRegistryEntry(), () -> context.canGenerateIn(LevelStem.OVERWORLD)),
                step,
                feature
        );
    }
}
