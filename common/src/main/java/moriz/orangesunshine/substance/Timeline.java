package moriz.orangesunshine.substance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.util.ExtraCodecs;

/**
 * The wiki phases of one route in wiki minutes (FS 4.3 midpoints). {@link #toTicks} converts them
 * with FS 3.2. Tick arrays hold onset, come-up, peak, offset and after-effects, in that order.
 */
public record Timeline(float onset, float comeup, float peak, float offset, float after) {
    /** FS 3.2: one wiki hour is one Minecraft hour (1000 ticks) at time scale 1. */
    public static final double TICKS_PER_WIKI_MINUTE = 1000.0 / 60.0;

    public static final Codec<Timeline> CODEC = RecordCodecBuilder.<Timeline>create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_FLOAT.fieldOf("onset").forGetter(Timeline::onset),
            ExtraCodecs.NON_NEGATIVE_FLOAT.fieldOf("comeup").forGetter(Timeline::comeup),
            ExtraCodecs.NON_NEGATIVE_FLOAT.fieldOf("peak").forGetter(Timeline::peak),
            ExtraCodecs.NON_NEGATIVE_FLOAT.fieldOf("offset").forGetter(Timeline::offset),
            ExtraCodecs.NON_NEGATIVE_FLOAT.fieldOf("after").forGetter(Timeline::after)
    ).apply(instance, Timeline::new)).validate(timeline -> timeline.onset + timeline.comeup + timeline.peak + timeline.offset > 0
            ? DataResult.success(timeline)
            : DataResult.error(() -> "onset + comeup + peak + offset must be above 0"));

    /**
     * FS 3.2: {@code ticks = wikiMinutes x 1000/60 x timeScale}, rounded. When onset, come-up, peak
     * and offset together are below {@code minActiveTicks}, those four scale up together to
     * {@code minActiveTicks}. After-effects never scale up.
     */
    public int[] toTicks(float timeScale, int minActiveTicks) {
        double factor = TICKS_PER_WIKI_MINUTE * timeScale;
        double[] ticks = {onset * factor, comeup * factor, peak * factor, offset * factor, after * factor};
        double active = ticks[0] + ticks[1] + ticks[2] + ticks[3];
        if (active > 0 && active < minActiveTicks) {
            double scaleUp = minActiveTicks / active;
            for (int i = 0; i < 4; i++) {
                ticks[i] *= scaleUp;
            }
        }
        int[] rounded = new int[ticks.length];
        for (int i = 0; i < ticks.length; i++) {
            rounded[i] = (int) Math.round(ticks[i]);
        }
        return rounded;
    }

    /**
     * FS 3.1 timeline curve: 0 at the start of the onset, rising linearly over onset and come-up to
     * 1, 1 through the peak, falling linearly to 0 at the end of the offset. 0 in {@code NONE} and
     * {@code AFTER} (after-effect-only effects use {@link #afterCurve}). Allocation-free.
     *
     * @param ticksInPhase the ticks in the phase; a fraction adds the partial tick of a frame
     * @param ticks the phase lengths from {@link #toTicks}
     */
    public static float curve(Phase phase, float ticksInPhase, int[] ticks) {
        return switch (phase) {
            case ONSET, COMEUP -> {
                int ramp = ticks[0] + ticks[1];
                if (ramp <= 0) {
                    yield 1f;
                }
                float elapsed = phase == Phase.ONSET ? ticksInPhase : ticks[0] + ticksInPhase;
                yield clamp(elapsed / ramp);
            }
            case PEAK -> 1f;
            case OFFSET -> ticks[3] <= 0 ? 0f : clamp(1f - ticksInPhase / ticks[3]);
            case NONE, AFTER -> 0f;
        };
    }

    /**
     * The curve of after-effect-only effects (FS 4.9 mark ‡): 1 at the start of the after-effects,
     * falling linearly to 0 at their end, the way the main curve falls over the offset. 0 in every
     * other phase and when the route has no after-effects. Allocation-free.
     *
     * @param ticksInPhase the ticks in the phase; a fraction adds the partial tick of a frame
     * @param ticks the phase lengths from {@link #toTicks}
     */
    public static float afterCurve(Phase phase, float ticksInPhase, int[] ticks) {
        return phase != Phase.AFTER || ticks[4] <= 0 ? 0f : clamp(1f - ticksInPhase / ticks[4]);
    }

    private static float clamp(float value) {
        return value < 0f ? 0f : (value > 1f ? 1f : value);
    }
}
