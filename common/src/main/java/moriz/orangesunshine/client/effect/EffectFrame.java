package moriz.orangesunshine.client.effect;

import moriz.orangesunshine.effect.EffectIntensities;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import org.joml.Matrix4f;
import org.joml.Vector3f;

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
    float frameSeconds;
    float shaderStepSeconds;
    boolean timeFixed;
    /** Crosshair distance in blocks, sampled in the client tick while {@code object_activation} is on. NaN otherwise. */
    float crosshairDistance = Float.NaN;

    // View state. One instance each, filled at the depth capture (Plan 4 Task 7). Identity or 0 until then.
    private final Matrix4f viewProj = new Matrix4f();
    private final Matrix4f invViewProj = new Matrix4f();
    private final Vector3f cameraPosFrac = new Vector3f();
    private float farPlane;
    private float cameraSpeed;
    private float turnRate;

    // Breakthrough director outputs (library section 4.3, phase encoding). Plan 4 Task 15b fills them.
    float worldVis = 1f;
    int btPhase;
    float btPhaseT;
    float btTime;
    float btTau;
    float cameraDrift;
    float cameraRoll;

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

    /**
     * True when every intensity is 0 and the breakthrough director is IDLE ({@code btPhase() == 0} and
     * {@code worldVis() == 1}, library section 1, sober cost). No effect then costs GPU or CPU time.
     */
    public boolean isSober() {
        return btPhase == 0 && worldVis == 1f && intensities.isEmpty();
    }

    /** Real time since the last frame in seconds, clamped to 0 to 0.25. It keeps running while the game is paused. */
    public float frameSeconds() {
        return frameSeconds;
    }

    /**
     * The change of {@link #timeSeconds()} since the last frame, unwrapped. 0 while the game is paused or the tick
     * rate is frozen, and never negative. Rate-dependent phases ({@code PhaseClocks}) advance by it.
     */
    public float shaderStepSeconds() {
        return shaderStepSeconds;
    }

    /**
     * True while {@link EffectOverrides#shaderTime} fixes {@link #timeSeconds()} (tests only). The step is then 0 and
     * the phase clocks sit at their rate times that time.
     */
    public boolean timeFixed() {
        return timeFixed;
    }

    /** View-projection matrix the level was drawn with, camera-relative. A reused instance. Identity until filled. */
    public Matrix4f viewProj() {
        return viewProj;
    }

    /** Inverse of {@link #viewProj()}. A reused instance. Identity until filled. */
    public Matrix4f invViewProj() {
        return invViewProj;
    }

    /** Camera position floor-modulo 60 blocks (library section 1, world anchoring). A reused instance. */
    public Vector3f cameraPosFrac() {
        return cameraPosFrac;
    }

    /** Far plane distance in blocks. 0 until filled. */
    public float farPlane() {
        return farPlane;
    }

    /** Camera speed in blocks per second. 0 until filled. */
    public float cameraSpeed() {
        return cameraSpeed;
    }

    /** Camera turn rate in radians per second. 0 until filled. */
    public float turnRate() {
        return turnRate;
    }

    /**
     * Sets the scalar view values. The depth capture calls it after it writes {@link #viewProj()},
     * {@link #invViewProj()} and {@link #cameraPosFrac()} in place. Does not allocate.
     */
    public void setView(float farPlane, float cameraSpeed, float turnRate) {
        this.farPlane = farPlane;
        this.cameraSpeed = cameraSpeed;
        this.turnRate = turnRate;
    }

    /** World visibility {@code WorldVis}, 0 to 1. 1 outside a breakthrough. */
    public float worldVis() {
        return worldVis;
    }

    /** Director phase: 0 IDLE, 1 ENTER, 2 IMMERSED A, 3 IMMERSED B, 4 RETURN, 5 AFTERGLOW. */
    public int btPhase() {
        return btPhase;
    }

    /** Progress inside the director phase, 0 to 1 (library section 4.3, phase encoding). */
    public float btPhaseT() {
        return btPhaseT;
    }

    /** {@code BtTime}: seconds since ENTER began. */
    public float btTime() {
        return btTime;
    }

    /** {@code tau}: seconds in IMMERSED. */
    public float btTau() {
        return btTau;
    }

    /** Out-of-body camera drift in blocks. 0 outside a breakthrough. */
    public float cameraDrift() {
        return cameraDrift;
    }

    /** Camera roll in degrees. 0 outside a breakthrough. */
    public float cameraRoll() {
        return cameraRoll;
    }

    /** Crosshair distance in blocks (at most 32), or NaN when the client tick did not sample it. */
    public float crosshairDistance() {
        return crosshairDistance;
    }

    /** Counts the filled frames. */
    public long frameIndex() {
        return frameIndex;
    }
}
