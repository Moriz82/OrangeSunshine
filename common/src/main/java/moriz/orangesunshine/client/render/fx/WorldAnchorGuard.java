package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.effect.EffectFrame;

/**
 * The fade of a world-anchored term under camera motion (library section 1, ruling P4-R7). The target is
 * {@code 1 - smoothstep(2, 3, (v + 8 w) / period)}, with {@code v} the camera speed in blocks per second, {@code w}
 * the turn rate in radians per second and 8 blocks the distance inside which one tile covers a screen region. The
 * factor moves toward the target by at most {@value #MAX_FALL} per second down and {@value #MAX_RISE} per second up,
 * stepped by {@link EffectFrame#frameSeconds()} (ruling P4-R9 C12). One instance lives in the uniform target, one
 * value per slot. It does not allocate.
 */
public final class WorldAnchorGuard {
    /** {@code W.SymAmount}, period twice the smaller tile of the cross-fade. */
    public static final int SYMMETRY = 0;
    public static final int COUNT = 1;
    /** Blocks per radian of turn: one mirror tile covers a screen region within this distance. */
    public static final float TURN_DISTANCE = 8f;
    public static final float MAX_FALL = 2f;
    public static final float MAX_RISE = 0.5f;

    private final float[] factors = {1f};

    /** Steps the factor of {@code slot} toward the target of {@code f}'s camera motion and returns it. */
    public float factor(EffectFrame f, float period, int slot) {
        float x = (f.cameraSpeed() + TURN_DISTANCE * f.turnRate()) / period;
        float s = Math.max(0f, Math.min(1f, x - 2f));
        float target = 1f - s * s * (3f - 2f * s);
        float dt = Math.max(0f, f.frameSeconds());
        float value = factors[slot];
        float delta = target - value;
        if (delta < -MAX_FALL * dt) {
            delta = -MAX_FALL * dt;
        } else if (delta > MAX_RISE * dt) {
            delta = MAX_RISE * dt;
        }
        value += delta;
        factors[slot] = value;
        return value;
    }
}
