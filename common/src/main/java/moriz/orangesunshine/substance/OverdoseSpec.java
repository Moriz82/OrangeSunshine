package moriz.orangesunshine.substance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageType;

/** FS 4.6: the substance overdoses when its effective units reach {@code lineUnits}, dealing {@code damage}. */
public record OverdoseSpec(float lineUnits, ResourceKey<DamageType> damage) {
    public static final Codec<OverdoseSpec> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.POSITIVE_FLOAT.fieldOf("line_units").forGetter(OverdoseSpec::lineUnits),
            ResourceKey.codec(Registries.DAMAGE_TYPE).fieldOf("damage").forGetter(OverdoseSpec::damage)
    ).apply(instance, OverdoseSpec::new));
}
