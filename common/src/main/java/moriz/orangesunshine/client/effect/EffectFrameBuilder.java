package moriz.orangesunshine.client.effect;

import moriz.orangesunshine.effect.MutableEffectIntensities;

/** Pure core of the per-frame update. It reads only its arguments and {@link EffectOverrides}, and does not allocate. */
public final class EffectFrameBuilder {
    private EffectFrameBuilder() {
    }

    /**
     * Fills {@code out} from {@code in}. Outside a world the frame is sober and neither the source nor the intensity
     * overrides run. An inactive source is not written.
     */
    public static void fill(EffectFrame out, FrameInputs in, ClientEffectSource source) {
        out.frameIndex++;
        out.partialTick = in.partialTick;
        out.gameTime = in.gameTime;
        out.timeSeconds = EffectClock.timeSeconds(in.gameTime, in.timePartialTick);
        out.width = in.width;
        out.height = in.height;
        out.flags = (in.eyesClosed ? EffectFrame.FLAG_EYES_CLOSED : 0) | (in.inWater ? EffectFrame.FLAG_IN_WATER : 0);
        out.seed = EffectOverrides.seedOr(in.seed);

        MutableEffectIntensities intensities = out.intensities;
        intensities.clear();
        if (!in.inWorld) {
            return;
        }
        if (source.isActive(in.player)) {
            source.write(in.player, in.partialTick, intensities);
        }
        EffectOverrides.applyTo(intensities);
    }
}
