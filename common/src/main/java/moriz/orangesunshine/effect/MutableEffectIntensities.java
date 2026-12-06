package moriz.orangesunshine.effect;

/** Intensity store backed by one array. Its methods do not allocate. */
public final class MutableEffectIntensities implements EffectIntensities, EffectSink {
    private final float[] values = new float[Effects.COUNT];
    private int nonZero;
    private int tintRgb;
    private int geometryStyle;
    private int breakthroughStyle = -1;

    @Override
    public float get(EffectKey key) {
        return values[key.index()];
    }

    @Override
    public float get(int index) {
        return values[index];
    }

    @Override
    public boolean isEmpty() {
        return nonZero == 0;
    }

    @Override
    public int tintRgb() {
        return tintRgb;
    }

    @Override
    public int geometryStyle() {
        return geometryStyle;
    }

    @Override
    public int breakthroughStyle() {
        return breakthroughStyle;
    }

    /** Probabilistic OR. Values that are not above 0 (including NaN) are ignored. The sum clamps to 1. */
    @Override
    public void add(EffectKey key, float value) {
        if (!(value > 0f)) {
            return;
        }
        float v = value > 1f ? 1f : value;
        int i = key.index();
        float old = values[i];
        if (old == 0f) {
            nonZero++;
        }
        values[i] = 1f - (1f - old) * (1f - v);
    }

    /** Replaces the value. Clamps to 0 to 1. Values that are not above 0 (including NaN) become 0. */
    public void set(EffectKey key, float value) {
        setIndex(key.index(), value);
    }

    private void setIndex(int i, float value) {
        float v = value > 0f ? (value > 1f ? 1f : value) : 0f;
        float old = values[i];
        if (old == 0f && v != 0f) {
            nonZero++;
        } else if (old != 0f && v == 0f) {
            nonZero--;
        }
        values[i] = v;
    }

    @Override
    public void setTintRgb(int rgb) {
        tintRgb = rgb;
    }

    @Override
    public void setGeometryStyle(int style) {
        geometryStyle = style;
    }

    @Override
    public void setBreakthroughStyle(int style) {
        breakthroughStyle = style;
    }

    public void clear() {
        java.util.Arrays.fill(values, 0f);
        nonZero = 0;
        tintRgb = 0;
        geometryStyle = 0;
        breakthroughStyle = -1;
    }

    public void copyFrom(EffectIntensities other) {
        for (int i = 0; i < values.length; i++) {
            setIndex(i, other.get(i));
        }
        tintRgb = other.tintRgb();
        geometryStyle = other.geometryStyle();
        breakthroughStyle = other.breakthroughStyle();
    }

    /**
     * Sets this to {@code a + (b - a) * t} per effect. The tint colour, geometry style and breakthrough style come from {@code b} when
     * {@code t >= 0.5} and from {@code a} otherwise, because they do not interpolate.
     */
    public void lerp(EffectIntensities a, EffectIntensities b, float t) {
        for (int i = 0; i < values.length; i++) {
            float x = a.get(i);
            setIndex(i, x + (b.get(i) - x) * t);
        }
        EffectIntensities style = t >= 0.5f ? b : a;
        tintRgb = style.tintRgb();
        geometryStyle = style.geometryStyle();
        breakthroughStyle = style.breakthroughStyle();
    }
}
