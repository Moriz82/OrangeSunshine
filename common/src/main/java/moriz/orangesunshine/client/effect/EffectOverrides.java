package moriz.orangesunshine.client.effect;

import java.util.Arrays;
import moriz.orangesunshine.effect.BreakthroughStyle;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;

/**
 * Forced intensities, a forced seed, a fixed shader time and a forced breakthrough phase for development and tests only (screenshot scenes,
 * debug commands, the benchmark). An intensity override replaces the source value of its key. Intensity and
 * breakthrough overrides apply only while a player is in a world.
 */
public final class EffectOverrides {
    private static final float[] VALUES = new float[Effects.COUNT];
    private static final boolean[] PRESENT = new boolean[Effects.COUNT];
    private static volatile int count;
    private static volatile boolean seeded;
    private static int seedValue;
    private static volatile boolean breakthroughForced;
    private static int btStyle = -1;
    private static int btPhase;
    private static float btPhaseT;
    private static volatile boolean breakthroughAudioMuted;
    /** The fixed shader time in seconds, NaN when shader time runs. */
    private static volatile float shaderTime = Float.NaN;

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

    /** Removes every override, including the seed, the breakthrough phase and the audio mute. */
    public static synchronized void clear() {
        Arrays.fill(PRESENT, false);
        Arrays.fill(VALUES, 0f);
        count = 0;
        seeded = false;
        seedValue = 0;
        breakthroughForced = false;
        btStyle = -1;
        btPhase = 0;
        btPhaseT = 0f;
        breakthroughAudioMuted = false;
        shaderTime = Float.NaN;
    }

    /**
     * Forces the breakthrough style, the director phase and {@code WorldVis} for that phase (library section 4.3,
     * phase encoding): IDLE and AFTERGLOW 1, ENTER {@code 1 - phaseT}, IMMERSED A and B 0, RETURN {@code phaseT}.
     * {@code style} is a {@link BreakthroughStyle} ordinal, {@code phase} 0 to 5, {@code phaseT} clamps to 0 to 1.
     * A {@code style} of -1 removes the override. Plan 4 Task 15b routes this through the director.
     */
    public static synchronized void breakthrough(int style, int phase, float phaseT) {
        if (style == -1) {
            breakthroughForced = false;
            btStyle = -1;
            btPhase = 0;
            btPhaseT = 0f;
            return;
        }
        if (style < 0 || style >= BreakthroughStyle.values().length) {
            throw new IllegalArgumentException("Unknown breakthrough style " + style);
        }
        if (phase < 0 || phase > 5) {
            throw new IllegalArgumentException("Unknown breakthrough phase " + phase);
        }
        btStyle = style;
        btPhase = phase;
        btPhaseT = phaseT > 0f ? Math.min(phaseT, 1f) : 0f;
        breakthroughForced = true;
    }

    /** Silences the breakthrough sound cues (Plan 4 Task 19 benchmark) until set false or {@link #clear()}. */
    public static void muteBreakthroughAudio(boolean mute) {
        breakthroughAudioMuted = mute;
    }

    public static boolean breakthroughAudioMuted() {
        return breakthroughAudioMuted;
    }

    /** Forces {@link EffectFrame#seed()} until {@link #clear()}. */
    public static synchronized void seed(int seed) {
        seedValue = seed;
        seeded = true;
    }

    /**
     * Fixes {@link EffectFrame#timeSeconds()} at {@code seconds} until {@link #clear()} or NaN (ruling P4-R13: the
     * screenshot harness shoots every key at one documented time, so a shot does not depend on the run).
     */
    public static void shaderTime(float seconds) {
        shaderTime = seconds;
    }

    static float shaderTimeOr(float fallback) {
        float t = shaderTime;
        return Float.isNaN(t) ? fallback : t;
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

    static void applyBreakthroughTo(EffectFrame frame) {
        if (!breakthroughForced) {
            return;
        }
        synchronized (EffectOverrides.class) {
            if (!breakthroughForced) {
                return;
            }
            float t = btPhaseT;
            frame.intensities.setBreakthroughStyle(btStyle);
            frame.btPhase = btPhase;
            frame.btPhaseT = btPhase == 0 ? 0f : t;
            frame.worldVis = switch (btPhase) {
                case 1 -> 1f - t;
                case 2, 3 -> 0f;
                case 4 -> t;
                default -> 1f;
            };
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
