package moriz.orangesunshine.neoforge.platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import moriz.orangesunshine.platform.WorldgenHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

/**
 * Records each {@link #addFeature} call.
 * The biome modifier type {@code orangesunshine:add_features_filtered} applies them,
 * through {@code data/orangesunshine/neoforge/biome_modifier/orangesunshine.json}.
 */
public final class NeoForgeWorldgenHelper implements WorldgenHelper {
    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();

    @Override
    public void addFeature(BiomeFilter filter, GenerationStep.Decoration step, ResourceKey<PlacedFeature> feature) {
        ENTRIES.add(new Entry(filter, step, feature));
    }

    private record Entry(BiomeFilter filter, GenerationStep.Decoration step, ResourceKey<PlacedFeature> feature) {}

    public record FilteredFeaturesModifier(HolderGetter<PlacedFeature> placedFeatures) implements BiomeModifier {
        public static final MapCodec<FilteredFeaturesModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                RegistryOps.retrieveGetter(Registries.PLACED_FEATURE)
        ).apply(instance, FilteredFeaturesModifier::new));

        @Override
        public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
            if (phase != Phase.ADD) {
                return;
            }
            BooleanSupplier inOverworld = () -> biome.is(BiomeTags.IS_OVERWORLD);
            for (Entry entry : ENTRIES) {
                if (entry.filter().test(biome, inOverworld)) {
                    builder.getGenerationSettings().addFeature(entry.step(), placedFeatures.getOrThrow(entry.feature()));
                }
            }
        }

        @Override
        public MapCodec<? extends BiomeModifier> codec() {
            return CODEC;
        }
    }
}
