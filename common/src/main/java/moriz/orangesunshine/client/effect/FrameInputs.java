package moriz.orangesunshine.client.effect;

import net.minecraft.client.player.AbstractClientPlayer;

/** The raw per-frame values that {@link EffectFrameBuilder} reads. One instance is reused every frame. */
public final class FrameInputs {
    /** False without a local player or level. The frame is then sober. */
    public boolean inWorld;
    /** The local player, or null. Unit tests set {@link #inWorld} without a player. */
    public AbstractClientPlayer player;
    /** Raw level game time. Server time packets can move it back. */
    public long gameTime;
    /**
     * Client-owned count of level ticks for shader time. It advances once per level tick, stops while the game is
     * paused or the tick rate is frozen, and server time packets never change it.
     */
    public long shaderTicks;
    /** Interpolation value, {@code DeltaTracker.getGameTimeDeltaPartialTick(true)}. */
    public float partialTick;
    /** Shader time value, {@code DeltaTracker.getGameTimeDeltaPartialTick(false)}, as vanilla global uniforms use. */
    public float timePartialTick;
    /** Main render target size in pixels. */
    public int width;
    public int height;
    public boolean eyesClosed;
    public boolean inWater;
    public int seed;
    /** Real frame delta in seconds, {@code DeltaTracker.getRealtimeDeltaTicks() / 20}. Clamped by the builder. */
    public float frameSeconds;
    /** Crosshair distance in blocks from the last client tick, or NaN when {@code object_activation} is off. */
    public float crosshairDistance = Float.NaN;

    // Breakthrough director outputs, interpolated by partial tick (Plan 4 Task 15b). Defaults: IDLE.
    public float worldVis = 1f;
    public int btPhase;
    public float btPhaseT;
    public float btTime;
    public float btTau;
    public float cameraDrift;
    public float cameraRoll;
}
