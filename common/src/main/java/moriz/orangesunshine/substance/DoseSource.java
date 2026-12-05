package moriz.orangesunshine.substance;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

/**
 * One use that doses a substance at a fixed tier (FS 4.2): an item used from the main hand, an item
 * in the off hand used through a device ({@code via}: bong, smoking_pipe or rig in the main hand),
 * or a drunk fluid. Exactly one of {@code item} and {@code fluid} is present, and {@code via} needs
 * {@code item}.
 */
public record DoseSource(Optional<Identifier> item, Optional<Identifier> via, Optional<Identifier> fluid, PotencyTier tier) {
    public static final Codec<DoseSource> CODEC = RecordCodecBuilder.<DoseSource>create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("item").forGetter(DoseSource::item),
            Identifier.CODEC.optionalFieldOf("via").forGetter(DoseSource::via),
            Identifier.CODEC.optionalFieldOf("fluid").forGetter(DoseSource::fluid),
            PotencyTier.CODEC.fieldOf("tier").forGetter(DoseSource::tier)
    ).apply(instance, DoseSource::new)).validate(DoseSource::validate);

    private static DataResult<DoseSource> validate(DoseSource source) {
        if (source.item.isPresent() == source.fluid.isPresent()) {
            return DataResult.error(() -> "a dose source needs exactly one of item and fluid");
        }
        if (source.via.isPresent() && source.item.isEmpty()) {
            return DataResult.error(() -> "via needs an item");
        }
        return DataResult.success(source);
    }
}
