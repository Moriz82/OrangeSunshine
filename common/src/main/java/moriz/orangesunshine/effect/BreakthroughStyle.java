package moriz.orangesunshine.effect;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/**
 * Styles of the {@code visual/breakthrough} module (owner decisions P4-R5, P4-R6;
 * {@code docs/effect-library.md} section 4.3). The substance-file field {@code breakthrough} names
 * one. The ordinal is passed to {@link EffectSink#setBreakthroughStyle}, and Plan 4 reads the same
 * order: DMT 0, FIVE_MEO_DMT 1, AYAHUASCA 2, KETAMINE 3, SALVIA 4, PCP 5. Do not reorder.
 */
public enum BreakthroughStyle implements StringRepresentable {
    DMT("dmt"),
    FIVE_MEO_DMT("5_meo_dmt"),
    AYAHUASCA("ayahuasca"),
    KETAMINE("ketamine"),
    SALVIA("salvia"),
    PCP("pcp");

    public static final Codec<BreakthroughStyle> CODEC = StringRepresentable.fromEnum(BreakthroughStyle::values);

    private static final BreakthroughStyle[] VALUES = values();

    private final String name;

    BreakthroughStyle(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** The style with ordinal {@code ordinal}. Throws for an ordinal outside 0 to 5. */
    public static BreakthroughStyle byOrdinal(int ordinal) {
        return VALUES[ordinal];
    }
}
