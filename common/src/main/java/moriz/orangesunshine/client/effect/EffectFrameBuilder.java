package moriz.orangesunshine.client.effect;

import moriz.orangesunshine.effect.MutableEffectIntensities;

/** Pure core of the per-frame update. It reads only its arguments and {@link EffectOverrides}, and does not allocate. */
public final class EffectFrameBuilder {
    /** Upper bound of {@link EffectFrame#frameSeconds()}. */
    static final float MAX_FRAME_SECONDS = 0.25f;

    private EffectFrameBuilder() {
    }

    /**
     * Fills {@code out} from {@code in}. Outside a world the intensities are 0 and neither the source nor the
     * overrides run. An inactive source is not written. The director outputs come from {@code in}, and a breakthrough
     * override replaces them.
     */
    public static void fill(EffectFrame out, FrameInputs in, ClientEffectSource source) {
        out.frameIndex++;
        out.partialTick = in.partialTick;
        out.gameTime = in.gameTime;
        // Within one tick count, time never steps back. When a tick freeze ends, the time partial tick drops from 1
        // to the residual while the count stays the same. A lower count is a reset and is taken as it is.
        long previousTicks = out.timeTicks;
        float previousPartial = out.timePartial;
        if (in.shaderTicks != out.timeTicks || in.timePartialTick > out.timePartial) {
            out.timeTicks = in.shaderTicks;
            out.timePartial = in.timePartialTick;
        }
        float step = ((out.timeTicks - previousTicks) + (out.timePartial - previousPartial)) / 20f;
        out.shaderStepSeconds = step > 0f ? step : 0f;
        float frameSeconds = in.frameSeconds;
        out.frameSeconds = frameSeconds > 0f ? Math.min(frameSeconds, MAX_FRAME_SECONDS) : 0f;
        out.timeSeconds = EffectClock.timeSeconds(out.timeTicks, out.timePartial);
        float fixedTime = EffectOverrides.shaderTimeOr(Float.NaN);
        out.timeFixed = !Float.isNaN(fixedTime);
        if (out.timeFixed) {
            out.timeSeconds = fixedTime;
            out.shaderStepSeconds = 0f;
        }
        out.crosshairDistance = in.crosshairDistance;
        out.width = in.width;
        out.height = in.height;
        out.flags = (in.eyesClosed ? EffectFrame.FLAG_EYES_CLOSED : 0) | (in.inWater ? EffectFrame.FLAG_IN_WATER : 0);
        out.seed = EffectOverrides.seedOr(in.seed);
        out.worldVis = in.worldVis;
        out.btPhase = in.btPhase;
        out.btPhaseT = in.btPhaseT;
        out.btTime = in.btTime;
        out.btTau = in.btTau;
        out.cameraDrift = in.cameraDrift;
        out.cameraRoll = in.cameraRoll;

        MutableEffectIntensities intensities = out.intensities;
        intensities.clear();
        if (!in.inWorld) {
            return;
        }
        if (source.isActive(in.player)) {
            source.write(in.player, in.partialTick, intensities);
        }
        EffectOverrides.applyTo(intensities);
        EffectOverrides.applyBreakthroughTo(out);
    }
}
