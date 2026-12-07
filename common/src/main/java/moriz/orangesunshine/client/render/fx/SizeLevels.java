package moriz.orangesunshine.client.render.fx;

/**
 * Rate-limited size levels of the world-anchored sizes (library section 1, size changes). A level moves toward its
 * target by at most 1 level per second of real time ({@code EffectFrame.frameSeconds()}, ruling P4-R9 C12). One
 * instance lives in the uniform target. It does not allocate.
 */
public final class SizeLevels {
    /** {@code W.SymTileLevel}. */
    public static final int SYM_TILE = 0;
    /** {@code W.SymAxes}: the cross-fade of the second mirror axis, 0 to 1. */
    public static final int SYM_AXES = 1;
    /** {@code C.PatternSizeLevel}. */
    public static final int PATTERN_SIZE = 2;
    /** {@code C.ShiftScaleLevel}. */
    public static final int SHIFT_SCALE = 3;
    public static final int COUNT = 4;
    /** Levels per second. */
    public static final float MAX_RATE = 1f;

    private final float[] levels = new float[COUNT];

    /** Moves the level of {@code slot} toward {@code target} by at most {@code dt} levels and returns it. */
    public float step(int slot, float target, float dt) {
        float level = levels[slot];
        float max = dt > 0f ? MAX_RATE * dt : 0f;
        float delta = target - level;
        if (delta > max) {
            delta = max;
        } else if (delta < -max) {
            delta = -max;
        }
        level += delta;
        levels[slot] = level;
        return level;
    }

    /** The current level of {@code slot}. */
    public float level(int slot) {
        return levels[slot];
    }
}
