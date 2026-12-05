package moriz.orangesunshine.substance;

import java.util.Locale;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/**
 * Styles of the {@code visual/geometry} module. The ordinal is passed to
 * {@code EffectSink.setGeometryStyle}, and Plan 4 reads the same order: LATTICE 0, FRACTAL 1,
 * ORGANIC 2, MECHANICAL 3. Do not reorder.
 */
public enum GeometryStyle implements StringRepresentable {
    LATTICE,
    FRACTAL,
    ORGANIC,
    MECHANICAL;

    public static final Codec<GeometryStyle> CODEC = StringRepresentable.fromEnum(GeometryStyle::values);

    private final String name = name().toLowerCase(Locale.ROOT);

    @Override
    public String getSerializedName() {
        return name;
    }
}
