package moriz.orangesunshine.substance;

import java.util.Locale;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/** Routes of administration (FS 4.2). Each route of a substance has its own timeline (FS 4.3). */
public enum Route implements StringRepresentable {
    ORAL,
    SUBLINGUAL,
    SMOKED,
    INSUFFLATED,
    INTRAVENOUS,
    INTRAMUSCULAR;

    public static final Codec<Route> CODEC = StringRepresentable.fromEnum(Route::values);

    private final String name = name().toLowerCase(Locale.ROOT);

    @Override
    public String getSerializedName() {
        return name;
    }
}
