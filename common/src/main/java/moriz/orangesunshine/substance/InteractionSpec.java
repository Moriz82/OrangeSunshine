package moriz.orangesunshine.substance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

/**
 * One interaction of FS 4.5. {@code with} is a substance id ({@code atropine} names a substance in
 * the namespace of the listing substance) or {@code #group}, one of the interaction groups of
 * {@link Substance#groups()}. The shipped files list every pair on both substances. The level of a
 * pair is the highest level that either substance lists for the other, and a substance never pairs
 * with itself.
 */
public record InteractionSpec(String with, RiskLevel level) {
    private static final Codec<String> WITH = Codec.STRING.validate(with -> with.startsWith("#")
            ? (Identifier.isValidPath(with.substring(1)) ? DataResult.success(with) : DataResult.error(() -> "invalid group " + with))
            : (Identifier.tryParse(with) != null ? DataResult.success(with) : DataResult.error(() -> "invalid substance id " + with)));

    public static final Codec<InteractionSpec> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WITH.fieldOf("with").forGetter(InteractionSpec::with),
            RiskLevel.CODEC.fieldOf("level").forGetter(InteractionSpec::level)
    ).apply(instance, InteractionSpec::new));
}
