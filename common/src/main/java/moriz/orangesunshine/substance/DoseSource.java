package moriz.orangesunshine.substance;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * One use that doses a substance at a fixed tier (FS 4.2): an item used from the main hand, an item
 * in the off hand used through a device ({@code via}: bong, smoking_pipe or rig in the main hand),
 * or a drunk fluid. Exactly one of {@code item} and {@code fluid} is present, and {@code via} needs
 * {@code item}.
 *
 * <ul>
 *   <li>{@code also}: secondary doses of the same use (FS 4.2 "+ caffeine threshold"). JSON {@code also},
 *       default empty.</li>
 *   <li>{@code distillation}: the lowest distillation count of the fluid that this source applies to.
 *       {@link SubstanceIndex#forFluid} picks the source with the highest count at or below the
 *       fluid's count. JSON {@code distillation}, default 0, only on a fluid source.</li>
 * </ul>
 */
public record DoseSource(Optional<Identifier> item, Optional<Identifier> via, Optional<Identifier> fluid, PotencyTier tier,
        List<SecondaryDose> also, int distillation) {
    public static final Codec<DoseSource> CODEC = RecordCodecBuilder.<DoseSource>create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("item").forGetter(DoseSource::item),
            Identifier.CODEC.optionalFieldOf("via").forGetter(DoseSource::via),
            Identifier.CODEC.optionalFieldOf("fluid").forGetter(DoseSource::fluid),
            PotencyTier.CODEC.fieldOf("tier").forGetter(DoseSource::tier),
            SecondaryDose.CODEC.listOf().optionalFieldOf("also", List.of()).forGetter(DoseSource::also),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("distillation", 0).forGetter(DoseSource::distillation)
    ).apply(instance, DoseSource::new)).validate(DoseSource::validate);

    public DoseSource {
        also = List.copyOf(also);
    }

    private static DataResult<DoseSource> validate(DoseSource source) {
        if (source.item.isPresent() == source.fluid.isPresent()) {
            return DataResult.error(() -> "a dose source needs exactly one of item and fluid");
        }
        if (source.via.isPresent() && source.item.isEmpty()) {
            return DataResult.error(() -> "via needs an item");
        }
        if (source.distillation != 0 && source.fluid.isEmpty()) {
            return DataResult.error(() -> "distillation needs a fluid");
        }
        return DataResult.success(source);
    }
}
