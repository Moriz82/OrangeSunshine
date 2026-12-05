package moriz.orangesunshine.client.effect;

/**
 * Monotonic shader time. It follows game time, so it stops while the game is paused or the tick rate is frozen.
 * It wraps every {@link #WRAP_TICKS} ticks (4096 s). A frequency that is a multiple of 1/64 Hz completes a whole
 * number of cycles in that span, so the wrap is invisible for frequencies from {@link #quantizeHz}.
 */
public final class EffectClock {
    public static final int WRAP_TICKS = 81920;

    private EffectClock() {
    }

    /** {@code ((gameTime % WRAP_TICKS) + partialTick) / 20}, in seconds. */
    public static float timeSeconds(long gameTime, float partialTick) {
        return (Math.floorMod(gameTime, WRAP_TICKS) + partialTick) / 20f;
    }

    /** Rounds to the nearest multiple of 1/64 Hz. */
    public static float quantizeHz(float hz) {
        return Math.round(hz * 64f) / 64f;
    }
}
