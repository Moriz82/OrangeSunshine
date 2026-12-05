package moriz.orangesunshine.substance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

/**
 * A second substance that one use also doses (FS 4.2, for example sourin_air also doses caffeine at
 * threshold). {@code substance} is a substance id or alias. {@link SubstanceIndex} resolves it into a
 * {@link SecondaryLookup}; an unknown id is logged and skipped.
 */
public record SecondaryDose(Identifier substance, PotencyTier tier) {
    public static final Codec<SecondaryDose> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("substance").forGetter(SecondaryDose::substance),
            PotencyTier.CODEC.fieldOf("tier").forGetter(SecondaryDose::tier)
    ).apply(instance, SecondaryDose::new));
}
