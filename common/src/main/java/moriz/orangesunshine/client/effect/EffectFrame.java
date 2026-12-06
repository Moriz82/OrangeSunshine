package moriz.orangesunshine.client.effect;

import moriz.orangesunshine.effect.EffectIntensities;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.MutableEffectIntensities;

/**
 * The effect values of one frame: intensities plus timing, size and flags. One instance is reused every frame and
 * only {@link EffectFrameBuilder} writes it. Every read is allocation free.
 */
public final class EffectFrame implements EffectIntensities {
    public static final int FLAG_EYES_CLOSED = 1;
    public static final int FLAG_IN_WATER = 2;

    final MutableEffectIntensities intensities = new MutableEffectIntensities();
    float partialTick;
    float timeSeconds;
    long gameTime;
    int seed;
    int width;
    int height;
    int flags;
    long frameIndex;
    /** The tick count and time partial tick behind {@link #timeSeconds}, kept so time never steps back. */
    long timeTicks;
    float timePartial;

    @Override
    public float get(EffectKey key) {
        return intensities.get(key);
    }

    @Override
    public float get(int index) {
        return intensities.get(index);
    }

    @Override
    public boolean isEmpty() {
        return intensities.isEmpty();
    }

    @Override
    public int tintRgb() {
        return intensities.tintRgb();
    }

    @Override
    public int geometryStyle() {
        return intensities.geometryStyle();
    }

    @Override
    public int breakthroughStyle() {
        return intensities.breakthroughStyle();
    }

    /** Interpolation value between the last and the next tick (0 to 1). Not the frame delta. */
    public float partialTick() {
        return partialTick;
    }

    /**
     * Shader time in seconds from {@link EffectClock#timeSeconds} and the client-owned tick count. It never steps
     * back, except at the {@link EffectClock#WRAP_TICKS} wrap.
     */
    public float timeSeconds() {
        return timeSeconds;
    }

    /** Raw level game time. Server time packets can move it back, so animations use {@link #timeSeconds()}. */
    public long gameTime() {
        return gameTime;
    }

    public int seed() {
        return seed;
    }

    /** Main render target width in pixels. */
    public int width() {
        return width;
    }

    /** Main render target height in pixels. */
    public int height() {
        return height;
    }

    /** {@link #FLAG_EYES_CLOSED} and {@link #FLAG_IN_WATER}. */
    public int flags() {
        return flags;
    }

    /** True when every intensity is 0. No effect then costs GPU or CPU time. */
    public boolean isSober() {
        return intensities.isEmpty();
    }

    /** Counts the filled frames. */
    public long frameIndex() {
        return frameIndex;
    }
}
