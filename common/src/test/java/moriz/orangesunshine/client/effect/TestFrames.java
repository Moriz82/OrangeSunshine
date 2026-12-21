package moriz.orangesunshine.client.effect;

import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;

/** Builds {@link EffectFrame} values for the render tests without a player or a level. */
public final class TestFrames {
    public static final int WIDTH = 1920;
    public static final int HEIGHT = 1080;

    private TestFrames() {
    }

    /** Every intensity 0, director IDLE, 1920 x 1080. */
    public static EffectFrame sober() {
        EffectFrame f = new EffectFrame();
        f.width = WIDTH;
        f.height = HEIGHT;
        f.timeSeconds = 12.5f;
        f.frameSeconds = 1 / 60f;
        f.shaderStepSeconds = 1 / 60f;
        f.seed = 42;
        return f;
    }

    /** One key at intensity 1. */
    public static EffectFrame only(EffectKey key) {
        EffectFrame f = sober();
        f.intensities.set(key, 1f);
        return f;
    }

    /** Every key at intensity 1, director IDLE. */
    public static EffectFrame allOne() {
        EffectFrame f = sober();
        for (EffectKey key : Effects.all()) {
            f.intensities.set(key, 1f);
        }
        return f;
    }

    /** {@link #allOne()} with another target size. */
    public static EffectFrame allOneAtSize(int width, int height) {
        EffectFrame f = allOne();
        f.width = width;
        f.height = height;
        return f;
    }

    /** Every key at 1 with the director IMMERSED A and the world hidden. */
    public static EffectFrame allOneWithBreakthrough() {
        return director(allOne(), 2, 0f);
    }

    /** Every intensity 0 and the director in {@code phase} with {@code worldVis}: a frame after a clear. */
    public static EffectFrame directorOnly(int phase, float worldVis) {
        return director(sober(), phase, worldVis);
    }

    /** A frame with one composite key active and the director in {@code phase}. */
    public static EffectFrame withPhase(int phase) {
        EffectFrame f = only(Effects.VISUAL_DISCONNECTION);
        f.btPhase = phase;
        f.worldVis = phase == 0 || phase == 5 ? 1f : 0.5f;
        return f;
    }

    /** A frame with one composite key active and the given flags. */
    public static EffectFrame withFlags(int flags) {
        EffectFrame f = only(Effects.INTERNAL_HALLUCINATION);
        f.flags = flags;
        return f;
    }

    /** Sets one intensity of {@code f}. */
    public static EffectFrame set(EffectFrame f, EffectKey key, float intensity) {
        f.intensities.set(key, intensity);
        return f;
    }

    /** Sets the shader step of {@code f}. */
    public static EffectFrame shaderStep(EffectFrame f, float seconds) {
        f.shaderStepSeconds = seconds;
        return f;
    }

    /** Sets the real frame time of {@code f} (size levels, fade-ins and the world-anchor guard, ruling P4-R9 C12). */
    public static EffectFrame frameSeconds(EffectFrame f, float seconds) {
        f.frameSeconds = seconds;
        return f;
    }

    /** Sets the flags of {@code f} ({@link EffectFrame#FLAG_IN_WATER}, {@link EffectFrame#FLAG_EYES_CLOSED}). */
    public static EffectFrame flags(EffectFrame f, int flags) {
        f.flags = flags;
        return f;
    }

    /** Advances the frame index of {@code f} by one, as the frame builder does each frame. */
    /** Sets the crosshair distance the client tick sampled. */
    public static EffectFrame crosshair(EffectFrame f, float blocks) {
        f.crosshairDistance = blocks;
        return f;
    }

    public static EffectFrame nextFrame(EffectFrame f) {
        f.frameIndex++;
        return f;
    }

    private static EffectFrame director(EffectFrame f, int phase, float worldVis) {
        f.btPhase = phase;
        f.worldVis = worldVis;
        f.intensities.setBreakthroughStyle(0);
        return f;
    }
}
