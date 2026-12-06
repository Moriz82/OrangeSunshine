package moriz.orangesunshine.config;

/** FS 13 {@code PSConfig.balancing.seizure} (judgment call 25): the seizure roll, cooldown and collapse length. */
public class SeizureConfig {
    /** FS 13 {@code balancing.seizure.chancePerSecond}: the chance of each once-per-second roll. */
    public float chancePerSecond = 0.04f;
    /** FS 13 {@code balancing.seizure.cooldownTicks}: ticks after a seizure before the next roll can trigger. */
    public int cooldownTicks = 2400;
    /** FS 13 {@code balancing.seizure.collapseTicks}: how long {@code physical/seizure} stays at 1.0. */
    public int collapseTicks = 100;
}
