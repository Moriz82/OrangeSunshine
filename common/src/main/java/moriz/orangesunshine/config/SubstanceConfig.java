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
     * FS 13 and owner decision P4-R6: the designed heavy-tier breakthrough of DMT, 5-MeO-DMT, ayahuasca, ketamine,
     * salvia and PCP. False: those six behave like every other substance at heavy.
     */
    public boolean breakthroughs = true;

    /** {@link #timeScale} in its FS 3.2 range, 0.1 to 10. NaN gives the minimum. */
    public float clampedTimeScale() {
        return !(timeScale >= MIN_TIME_SCALE) ? MIN_TIME_SCALE : Math.min(timeScale, MAX_TIME_SCALE);
    }
}
