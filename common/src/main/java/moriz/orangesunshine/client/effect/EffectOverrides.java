package moriz.orangesunshine.client.effect;

import java.util.Arrays;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;

/**
 * Forced intensities and a forced seed for development and tests only (screenshot scenes, debug commands). An
 * intensity override replaces the source value of its key. Intensity overrides apply only while a player is in a world.
 */
public final class EffectOverrides {
    private static final float[] VALUES = new float[Effects.COUNT];
    private static final boolean[] PRESENT = new boolean[Effects.COUNT];
    private static volatile int count;
    private static volatile boolean seeded;
    private static int seedValue;

    private EffectOverrides() {
    }

    public static synchronized void set(EffectKey key, float value) {
        int i = key.index();
        if (!PRESENT[i]) {
            PRESENT[i] = true;
            count++;
        }
        VALUES[i] = value;
    }

    /** Removes every override, including the seed. */
    public static synchronized void clear() {
        Arrays.fill(PRESENT, false);
        Arrays.fill(VALUES, 0f);
        count = 0;
        seeded = false;
        seedValue = 0;
    }

    /** Forces {@link EffectFrame#seed()} until {@link #clear()}. */
    public static synchronized void seed(int seed) {
        seedValue = seed;
        seeded = true;
    }

    /** True when at least one intensity override is set. */
    public static boolean any() {
        return count != 0;
    }

    static void applyTo(MutableEffectIntensities target) {
        if (count == 0) {
            return;
        }
        synchronized (EffectOverrides.class) {
            for (int i = 0; i < PRESENT.length; i++) {
                if (PRESENT[i]) {
                    target.set(Effects.byIndex(i), VALUES[i]);
                }
            }
        }
    }

    static int seedOr(int fallback) {
        if (!seeded) {
            return fallback;
        }
        synchronized (EffectOverrides.class) {
            return seeded ? seedValue : fallback;
        }
    }
}
