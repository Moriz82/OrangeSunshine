package moriz.orangesunshine.substance;

import java.util.Locale;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/** Interaction risk levels of FS 4.5, from lowest to highest. */
public enum RiskLevel implements StringRepresentable {
    CAUTION,
    UNSAFE,
    DANGEROUS;

    public static final Codec<RiskLevel> CODEC = StringRepresentable.fromEnum(RiskLevel::values);

    private final String name = name().toLowerCase(Locale.ROOT);

    @Override
    public String getSerializedName() {
        return name;
    }
}
