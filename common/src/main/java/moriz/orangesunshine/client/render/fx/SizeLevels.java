package moriz.orangesunshine.client.render.fx;

/**
 * Rate-limited size levels of the world-anchored sizes (library section 1, size changes) and the fade-ins of the
 * world-anchored terms. A level moves toward its target by at most 1 level per second of real time
 * ({@code EffectFrame.frameSeconds()}, ruling P4-R9 C12). A fade-in rises from 0 to 1 over its time and starts again
 * from 0 after a frame without its module. One instance lives in the uniform target. It does not allocate.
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
    /** The symmetry fade-in, 0 to 1 (library section 4.1: 3 / 2.5 / 2 s). */
    public static final int SYM_FADE = 4;
    public static final int COUNT = 5;
    /** Levels per second. */
    public static final float MAX_RATE = 1f;

    private final float[] levels = new float[COUNT];
    /** The frame index of the last {@link #fadeIn} call per slot, -1 before the first. */
    private final long[] lastFrame = {-1L, -1L, -1L, -1L, -1L};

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

    /**
     * Raises the fade of {@code slot} by {@code dt / seconds} up to 1 and returns it. When the previous call was not
     * in this frame or the frame before ({@code frameIndex}), the module was off, so the fade starts again from 0.
     */
    public float fadeIn(int slot, float seconds, float dt, long frameIndex) {
        long last = lastFrame[slot];
        if (last < 0L || frameIndex - last > 1L || frameIndex < last) {
            levels[slot] = 0f;
        }
        lastFrame[slot] = frameIndex;
        float level = levels[slot];
        if (dt > 0f) {
            level = seconds > 0f ? Math.min(1f, level + dt / seconds) : 1f;
        }
        levels[slot] = level;
        return level;
    }

    /** The current level of {@code slot}. */
    public float level(int slot) {
        return levels[slot];
    }
}
