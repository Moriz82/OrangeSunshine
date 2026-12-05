package moriz.orangesunshine.config;

/**
 * The {@code balancing.substances} block of the config (FS 13). Gson fills the fields; a missing
 * field keeps its default.
 */
public class SubstanceConfig {
    /** FS 3.2 range of {@link #timeScale}. */
    public static final float MIN_TIME_SCALE = 0.1f;
    public static final float MAX_TIME_SCALE = 10f;
    /** FS 3.2 default of {@link #minActiveTicks}. */
    public static final int DEFAULT_MIN_ACTIVE_TICKS = 1200;

    /** FS 3.2: wiki minutes to ticks factor, also for tolerance half-lives. */
    public float timeScale = 1.0f;
    /** FS 3.2: onset, come-up, peak and offset together last at least this many ticks. */
    public int minActiveTicks = DEFAULT_MIN_ACTIVE_TICKS;
    public boolean interactionDamage = true;
    public boolean lethalInteractions = true;
    public boolean overdose = true;
    /** FS 13 {@code counterfeitLaceChance}: the chance that a dealer PERC-30 ({@code unknown} contents) is laced (FS 4.7). */
    public float counterfeitLaceChance = 0.3f;
    public float ergotDropChance = 0.05f;
    public float riftSaltDropChance = 0.25f;
    /** FS 13 {@code smokersCough}: heavy smoking adds a cough and a short slowness (judgment call 20). */
    public boolean smokersCough = true;
    /**
     * FS 13 {@code PSConfig.balancing.seizure} (judgment call 25). It lives here for now, so the
     * substance engine reads one config block. Task 16 (config rework) moves it to its FS 13 place.
     */
    public SeizureConfig seizure = new SeizureConfig();

    /** FS 13 {@code balancing.seizure}: the seizure roll, cooldown and collapse length. */
    public static class SeizureConfig {
        /** FS 13 {@code balancing.seizure.chancePerSecond}: the chance of each once-per-second roll. */
        public float chancePerSecond = 0.04f;
        /** FS 13 {@code balancing.seizure.cooldownTicks}: ticks after a seizure before the next roll can trigger. */
        public int cooldownTicks = 2400;
        /** FS 13 {@code balancing.seizure.collapseTicks}: how long {@code physical/seizure} stays at 1.0. */
        public int collapseTicks = 100;
    }

    /** {@link #timeScale} in its FS 3.2 range, 0.1 to 10. NaN gives the minimum. */
    public float clampedTimeScale() {
        return !(timeScale >= MIN_TIME_SCALE) ? MIN_TIME_SCALE : Math.min(timeScale, MAX_TIME_SCALE);
    }
}
