package moriz.orangesunshine.client.effect;

/**
 * Shader time from a tick count and a partial tick. {@link ClientEffects} passes its own count of level ticks, not
 * the level game time, because server time packets can move the level time back. The count stops while the game is
 * paused or the tick rate is frozen, so the effects freeze too.
 *
 * <p>Time wraps every {@link #WRAP_TICKS} ticks (4096 s). A frequency that is a multiple of 1/64 Hz completes a
 * whole number of cycles in that span, so the wrap is invisible for frequencies from {@link #quantizeHz}.
 */
public final class EffectClock {
    public static final int WRAP_TICKS = 81920;

    private EffectClock() {
    }

    /** {@code ((ticks % WRAP_TICKS) + partialTick) / 20}, in seconds. */
    public static float timeSeconds(long ticks, float partialTick) {
        return (Math.floorMod(ticks, WRAP_TICKS) + partialTick) / 20f;
    }

    /** Rounds to the nearest multiple of 1/64 Hz. */
    public static float quantizeHz(float hz) {
        return Math.round(hz * 64f) / 64f;
    }
}
