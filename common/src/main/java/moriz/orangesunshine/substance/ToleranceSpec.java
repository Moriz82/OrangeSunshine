package moriz.orangesunshine.substance;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * Tolerance of a substance (FS 3.3, 4.1, 4.4). Times are in Minecraft days (one wiki day is one
 * Minecraft day). A completed dose adds {@code gain x units / 3}. A negative gain is reverse
 * tolerance (kava). {@code group} is the cross-tolerance group: a dose adds half its gain to every
 * other member. {@code receivesFrom} lists groups that give this substance half their gain without
 * receiving any back. A half-life of 0 means no tolerance (FS "-"), which needs a gain of 0, no group
 * and nothing in {@code receivesFrom}.
 */
public record ToleranceSpec(float halfLifeDays, float baselineDays, float gain, Optional<String> group, List<String> receivesFrom) {
    private static final Codec<String> GROUP = Codec.STRING.validate(group -> Identifier.isValidPath(group)
            ? DataResult.success(group)
            : DataResult.error(() -> "invalid tolerance group " + group));

    public static final Codec<ToleranceSpec> CODEC = RecordCodecBuilder.<ToleranceSpec>create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_FLOAT.fieldOf("half_life_days").forGetter(ToleranceSpec::halfLifeDays),
            ExtraCodecs.NON_NEGATIVE_FLOAT.fieldOf("baseline_days").forGetter(ToleranceSpec::baselineDays),
            ExtraCodecs.floatRange(-1f, 1f).fieldOf("gain").forGetter(ToleranceSpec::gain),
            GROUP.optionalFieldOf("group").forGetter(ToleranceSpec::group),
            GROUP.listOf().optionalFieldOf("receives_from", List.of()).forGetter(ToleranceSpec::receivesFrom)
    ).apply(instance, ToleranceSpec::new)).validate(ToleranceSpec::validate);

    public ToleranceSpec {
        receivesFrom = List.copyOf(receivesFrom);
    }

    private static DataResult<ToleranceSpec> validate(ToleranceSpec spec) {
        boolean builds = spec.gain != 0f || spec.group.isPresent() || !spec.receivesFrom.isEmpty();
        return builds && !(spec.halfLifeDays > 0f)
                ? DataResult.error(() -> "a tolerance with a gain, a group or receives_from needs a half-life above 0")
                : DataResult.success(spec);
    }
}
