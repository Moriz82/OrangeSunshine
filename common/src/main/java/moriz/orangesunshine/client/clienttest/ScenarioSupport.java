package moriz.orangesunshine.client.clienttest;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import moriz.orangesunshine.client.clienttest.EffectExpectations.Kind;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.client.effect.ClientEffects;
import moriz.orangesunshine.client.effect.EffectOverrides;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;

/**
 * Shots of the effect screenshot scenarios (Plan 4 Task 6). It forces intensities through {@link EffectOverrides}
 * (always with seed {@value EffectScene#SEED}) and names each shot {@code <dir>/<id>_<intensity>.png}, with
 * {@code <id>} the key path with {@code /} as {@code _}. After any override change it waits until the frames have
 * summed {@value #SETTLE_SECONDS} s of {@code frameSeconds} before the next shot, so size levels and fade-ins settle
 * while the tick count is frozen (ruling P4-R9 C12).
 */
public final class ScenarioSupport {
    public static final double SETTLE_SECONDS = 3.5;
    /** {@code frameSeconds} is clamped to 0.25 s per frame, so 3.5 s of it needs at least this many frames. */
    static final int SETTLE_MIN_FRAMES = 14;
    private static final int SETTLE_MAX_TICKS = 2000;

    private final ScenarioHost host;
    private final String dir;
    private final Map<String, Integer> shotCounts = new HashMap<>();
    /** The overrides now applied (key path to intensity), or {@code null} after a scene change. */
    private Map<String, Float> applied;
    /** A breakthrough phase forced by {@link #breakthrough} and not yet released. */
    private boolean breakthroughForced;
    private Variant variant = Variant.DAY;

    /** {@code dir} is the shot folder relative to {@link ScenarioHost#outputDir()}. */
    public ScenarioSupport(ScenarioHost host, String dir) {
        this.host = host;
        this.dir = dir;
    }

    public ScenarioHost host() {
        return host;
    }

    /** Builds the scene for {@code variant} ({@link EffectScene#setUp}), with no override. */
    public void setUp(Variant variant) {
        EffectScene.setUp(host, variant);
        this.variant = variant;
        this.applied = null;
    }

    public Variant variant() {
        return variant;
    }

    /** Every {@link Kind#SCREEN} key at {@code intensity}. */
    public void overrideAllScreen(float intensity) {
        Map<EffectKey, Float> values = new HashMap<>();
        for (EffectKey key : Effects.all()) {
            if (EffectExpectations.kind(key) == Kind.SCREEN) {
                values.put(key, intensity);
            }
        }
        override(values);
    }

    /** Exactly {@code values}: every other key has no override. */
    public void override(Map<EffectKey, Float> values) {
        Map<String, Float> wanted = new TreeMap<>();
        values.forEach((key, value) -> wanted.put(key.id().getPath(), value));
        if (wanted.equals(applied) && !breakthroughForced) {
            return;
        }
        host.onClient(client -> {
            EffectOverrides.clear();
            EffectOverrides.seed(EffectScene.SEED);
            values.forEach(EffectOverrides::set);
            return null;
        });
        applied = null;
        breakthroughForced = false;
        settle();
        applied = wanted;
    }

    public void clearOverrides() {
        override(Map.of());
    }

    /**
     * Marks the overrides as changed outside this instance (a recording that sets them frame by frame), so the next
     * {@link #override} applies its values and settles even when they equal the last ones.
     */
    public void invalidate() {
        applied = null;
    }

    /**
     * Forces the breakthrough director ({@link EffectOverrides#breakthrough}) with no other override, then settles.
     * Any later override change, {@link #clearOverrides()} included, releases it and settles again.
     */
    public void breakthrough(int style, int phase, float phaseT) {
        host.onClient(client -> {
            EffectOverrides.clear();
            EffectOverrides.seed(EffectScene.SEED);
            EffectOverrides.breakthrough(style, phase, phaseT);
            return null;
        });
        applied = null;
        breakthroughForced = true;
        settle();
        applied = Map.of();
    }

    /**
     * Releases a phase forced by {@link #breakthrough}. The next shot settles first, so the director's return to
     * IDLE never reaches a baseline. Safe to call when nothing is forced.
     */
    public void releaseBreakthrough() {
        host.onClient(client -> {
            EffectOverrides.breakthrough(-1, 0, 0f);
            return null;
        });
        if (breakthroughForced) {
            breakthroughForced = false;
            applied = null;
        }
    }

    /** {@code key} alone at {@code intensity}, shot as {@code <id>_<intensity>}. */
    public Image shot(EffectKey key, float intensity) {
        override(Map.of(key, intensity));
        return shot(key.id().getPath().replace('/', '_') + "_" + format(intensity));
    }

    /** The sober scene, shot as {@code baseline_<variant>}. */
    public Image baseline() {
        clearOverrides();
        return shot("baseline_" + variant.name().toLowerCase(Locale.ROOT));
    }

    /**
     * The current state, shot as {@code <dir>/<name>.png}. A name already shot by this instance gets the suffix
     * {@code _2}, {@code _3} and so on, so repeated shots stay as evidence. An open screen (a pause menu after outside
     * input, for example) stops the scenario, so no shot measures a menu instead of the scene.
     */
    public Image shot(String name) {
        if (applied == null) {
            settle();
            applied = Map.of();
        }
        String screen = host.onClient(client -> client.screen == null ? null : client.screen.getClass().getName());
        if (screen != null) {
            throw new IllegalStateException("a screen is open before the shot " + name + ": " + screen);
        }
        int n = shotCounts.merge(name, 1, Integer::sum);
        return host.screenshot(dir + "/" + (n == 1 ? name : name + "_" + n));
    }

    /** The path relative to the output folder of the shot {@code name}. */
    public String shotPath(String name) {
        return dir + "/" + name + ".png";
    }

    /** {@link #shotPath} without {@code .png}, the name {@link ScenarioHost#windowScreenshot} takes. */
    public String shotPathWithoutExtension(String name) {
        return dir + "/" + name;
    }

    /**
     * Waits until the frames drawn since the call have summed {@value #SETTLE_SECONDS} s of {@code frameSeconds}
     * ({@link ClientEffects#elapsedFrameSeconds()}, the time base of the size levels and fade-ins) and at least
     * {@value #SETTLE_MIN_FRAMES} frames were drawn. Fails the scenario with the sums reached after
     * {@value #SETTLE_MAX_TICKS} ticks.
     */
    public void settle() {
        double start = elapsedFrameSeconds();
        long firstFrame = frameIndex();
        try {
            host.waitUntil(() -> elapsedFrameSeconds() - start >= SETTLE_SECONDS && frameIndex() - firstFrame >= SETTLE_MIN_FRAMES,
                    SETTLE_MAX_TICKS);
        } catch (AssertionError e) {
            throw new AssertionError(String.format(Locale.ROOT,
                    "settle: %.3f s of frameSeconds in %d frames after %d ticks, needs %.1f s and %d frames",
                    elapsedFrameSeconds() - start, frameIndex() - firstFrame, SETTLE_MAX_TICKS, SETTLE_SECONDS,
                    SETTLE_MIN_FRAMES), e);
        }
    }

    private double elapsedFrameSeconds() {
        return host.onClient(client -> ClientEffects.elapsedFrameSeconds());
    }

    private long frameIndex() {
        return host.onClient(client -> ClientEffects.frame().frameIndex());
    }

    /** {@code 0.25} as {@code 0.25}, {@code 1} as {@code 1}, at most 4 decimals. */
    public static String format(float intensity) {
        String s = new BigDecimal(String.format(Locale.ROOT, "%.4f", intensity)).stripTrailingZeros().toPlainString();
        return s.equals("-0") ? "0" : s;
    }
}
