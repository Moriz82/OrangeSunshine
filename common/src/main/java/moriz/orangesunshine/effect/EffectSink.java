package moriz.orangesunshine.effect;

/** Write side. Several contributions to one key combine as {@code 1 - (1 - a)(1 - b)}. */
public interface EffectSink {
    void add(EffectKey key, float value);

    void setTintRgb(int rgb);

    void setGeometryStyle(int style);

    /**
     * The {@link BreakthroughStyle} ordinal of the strongest breakthrough substance (owner decision P4-R5).
     * A default no-op, so a sink that does not draw breakthroughs ignores it.
     */
    default void setBreakthroughStyle(int style) {
    }
}
