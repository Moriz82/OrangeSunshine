package moriz.orangesunshine.effect;

/** Read-only view of the effect intensities (0 to 1) plus the shared tint colour and geometry style. */
public interface EffectIntensities {
    float get(EffectKey key);

    float get(int index);

    /** True when every intensity is 0. */
    boolean isEmpty();

    int tintRgb();

    int geometryStyle();
}
