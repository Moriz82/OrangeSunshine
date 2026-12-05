package moriz.orangesunshine.substance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * One effect of a substance (FS 4.9). {@code effect} is an id of the effect library
 * ({@code Effects.isKnown}). An omitted id is legal and writes nothing. An alias writes to its
 * target module. The intensity is 0 below the {@code start} tier and rises linearly to 1 at heavy
 * (FS 3.1), times {@code weight}. An {@code afterOnly} effect acts only in the after-effects phase
 * (FS 4.9 mark ‡).
 */
public record EffectEntry(Identifier effect, float weight, PotencyTier start, boolean afterOnly) {
    public static final Codec<EffectEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("effect").forGetter(EffectEntry::effect),
            ExtraCodecs.NON_NEGATIVE_FLOAT.optionalFieldOf("weight", 1f).forGetter(EffectEntry::weight),
            PotencyTier.CODEC.fieldOf("start").forGetter(EffectEntry::start),
            Codec.BOOL.optionalFieldOf("after_only", false).forGetter(EffectEntry::afterOnly)
    ).apply(instance, EffectEntry::new));
}
