package moriz.orangesunshine.client.render.fx;

/**
 * The distance {@code object_activation} breathes around (ruling P4-R15, 3). The client tick samples the crosshair
 * distance. This class eases it per frame with a time constant of {@value #TAU} s. A jump of more than 25 percent
 * fades the breathing out, switches the target at fade 0 and fades it in again, so the scale centre never slides
 * through the scene. It does not allocate.
 */
public final class BreatheTarget {
    /** The farthest sampled distance in blocks. */
    public static final float MAX_DISTANCE = 32f;
    /** Ease and fade time constant in seconds. */
    static final float TAU = 0.3f;
    /** A relative change above this share is a jump. */
    static final float JUMP = 0.25f;
    /** Below this distance a jump is measured against it, so the target does not flicker on a very close block. */
    private static final float MIN_REFERENCE = 1f;

    private float target;
    private float fade;
    private boolean has;
    private long lastFrame = -1L;

    /** {@link #step(float, float)} that starts over when the module was off in the frame before {@code frameIndex}. */
    public void step(float sample, float dt, long frameIndex) {
        if (lastFrame < 0L || frameIndex - lastFrame > 1L || frameIndex < lastFrame) {
            reset();
        }
        lastFrame = frameIndex;
        step(sample, dt);
    }

    /** Advances by {@code dt} seconds with the crosshair distance {@code sample}, NaN when none was sampled. */
    public void step(float sample, float dt) {
        float rate = Math.max(dt, 0f) / TAU;
        if (Float.isNaN(sample)) {
            fade = Math.max(0f, fade - rate);
            return;
        }
        float s = Math.min(Math.max(sample, 0f), MAX_DISTANCE);
        if (!has) {
            has = true;
            target = s;
            fade = Math.min(1f, fade + rate);
            return;
        }
        if (Math.abs(s - target) > JUMP * Math.max(target, MIN_REFERENCE)) {
            fade -= rate;
            if (fade <= 1e-5f) {
                fade = 0f;
                target = s;
            }
            return;
        }
        target += (s - target) * (float) (1.0 - Math.exp(-Math.max(dt, 0f) / TAU));
        fade = Math.min(1f, fade + rate);
    }

    /** The eased distance in blocks. */
    public float target() {
        return target;
    }

    /** 0..1: the breathing amount multiplier. */
    public float fade() {
        return fade;
    }

    public void reset() {
        target = 0f;
        fade = 0f;
        has = false;
    }
}
