package moriz.orangesunshine.fluid.container;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/**
 * The fill level of a fluid container or tank in words (ruling P3-R62, FS 1.2: a tooltip shows no
 * quantity). Each level has one lang key {@code orangesunshine.fluid.fill.<name>}.
 */
public enum FillLevel {
    EMPTY,
    LOW,
    HALF,
    HIGH,
    FULL;

    private final Component text = Component.translatable("orangesunshine.fluid.fill." + name().toLowerCase(Locale.ROOT));

    /** Empty at 0, full at the capacity, otherwise low below a third, half below two thirds, else high. */
    public static FillLevel of(int level, int capacity) {
        if (level <= 0) {
            return EMPTY;
        }
        if (level >= capacity) {
            return FULL;
        }
        if (level * 3 < capacity) {
            return LOW;
        }
        return level * 3 < capacity * 2 ? HALF : HIGH;
    }

    public Component text() {
        return text;
    }
}
