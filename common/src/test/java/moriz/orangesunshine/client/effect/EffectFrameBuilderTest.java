package moriz.orangesunshine.client.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.test.AllocationProbe;
import net.minecraft.client.player.AbstractClientPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class EffectFrameBuilderTest {
    private final EffectFrame frame = new EffectFrame();
    private final FrameInputs inputs = new FrameInputs();
    private final CountingSource activeSource = new CountingSource(true);
    private final CountingSource inactiveSource = new CountingSource(false);

    /** Counts writes. The unit tests run without a player, so the player argument is null here. */
    private static final class CountingSource implements ClientEffectSource {
        private final boolean active;
        int writes;
        float lastPartialTick = Float.NaN;

        CountingSource(boolean active) {
            this.active = active;
        }

        @Override
        public boolean isActive(AbstractClientPlayer player) {
            return active;
        }

        @Override
        public void write(AbstractClientPlayer player, float partialTick, EffectSink sink) {
            writes++;
            lastPartialTick = partialTick;
            sink.add(Effects.VISUAL_DRIFTING, 0.5f);
            sink.setTintRgb(0x336699);
        }
    }

    private CountingSource active() {
        return activeSource;
    }

    private CountingSource inactive() {
        return inactiveSource;
    }

    @BeforeEach
    void setUp() {
        EffectOverrides.clear();
        inputs.inWorld = true;
        inputs.gameTime = 100L;
        inputs.shaderTicks = 100L;
        inputs.partialTick = 0.5f;
        inputs.timePartialTick = 0.5f;
        inputs.width = 854;
        inputs.height = 480;
        inputs.seed = 7;
    }

    @AfterEach
    void tearDown() {
        EffectOverrides.clear();
    }

    @Test
    void soberSkipsSourceWrite() {
        CountingSource src = inactive();
        EffectFrameBuilder.fill(frame, inputs, src);
        assertTrue(frame.isSober());
        assertEquals(0, src.writes);
    }

    @Test
    void overridesMakeFrameActive() {
        EffectOverrides.set(Effects.TRACERS, 0.5f);
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertFalse(frame.isSober());
        assertEquals(0.5f, frame.get(Effects.TRACERS));
    }

    @Test
    void partialTickIsInterpolationValueNotFrameDelta() {
        inputs.partialTick = 0.25f;
        EffectFrameBuilder.fill(frame, inputs, active());
        assertEquals(0.25f, frame.partialTick());
        assertEquals(0.25f, active().lastPartialTick);
    }

    @Test
    void activeSourceWritesOncePerFrame() {
        EffectFrameBuilder.fill(frame, inputs, active());
        assertEquals(1, active().writes);
        assertFalse(frame.isSober());
        assertEquals(0.5f, frame.get(Effects.VISUAL_DRIFTING));
        assertEquals(0.5f, frame.get(Effects.VISUAL_DRIFTING.index()));
        assertEquals(0x336699, frame.tintRgb());
    }

    @Test
    void overrideReplacesSourceValue() {
        EffectOverrides.set(Effects.VISUAL_DRIFTING, 0.2f);
        EffectFrameBuilder.fill(frame, inputs, active());
        assertEquals(0.2f, frame.get(Effects.VISUAL_DRIFTING), 1e-6f);
        assertTrue(EffectOverrides.any());
        EffectOverrides.clear();
        assertFalse(EffectOverrides.any());
        EffectFrameBuilder.fill(frame, inputs, active());
        assertEquals(0.5f, frame.get(Effects.VISUAL_DRIFTING), 1e-6f);
    }

    @Test
    void noWorldIsSoberEvenWithOverrides() {
        inputs.inWorld = false;
        EffectOverrides.set(Effects.TRACERS, 1f);
        EffectFrameBuilder.fill(frame, inputs, active());
        assertTrue(frame.isSober());
        assertEquals(0, active().writes);
    }

    @Test
    void previousFrameIsCleared() {
        EffectFrameBuilder.fill(frame, inputs, active());
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertTrue(frame.isSober());
        assertTrue(frame.isEmpty());
        assertEquals(0, frame.tintRgb());
    }

    @Test
    void shaderTimeUsesShaderTicksAndTimePartialTick() {
        inputs.gameTime = 99L;
        inputs.shaderTicks = 1234L;
        inputs.partialTick = 0.25f;
        inputs.timePartialTick = 1f;
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(99L, frame.gameTime());
        assertEquals(EffectClock.timeSeconds(1234L, 1f), frame.timeSeconds());
    }

    /** Client ticks with a server time packet that moves the level time back 3 ticks (server lag). */
    @Test
    void shaderTimeIgnoresBackwardServerTimeCorrection() {
        long[] levelTime = {1000, 1001, 1002, 1003, 1004, 1005, 1002, 1003, 1004, 1005, 1006, 1007};
        float[] partials = {0f, 0.25f, 0.5f, 0.75f};
        long shaderTicks = 500L;
        float previous = Float.NEGATIVE_INFINITY;
        float tickStart = Float.NaN;
        for (long rawTime : levelTime) {
            shaderTicks++;
            for (float partial : partials) {
                inputs.gameTime = rawTime;
                inputs.shaderTicks = shaderTicks;
                inputs.timePartialTick = partial;
                EffectFrameBuilder.fill(frame, inputs, inactive());
                assertEquals(rawTime, frame.gameTime());
                assertTrue(frame.timeSeconds() >= previous, "shader time stepped back at level time " + rawTime + " + " + partial);
                if (partial == 0f) {
                    if (!Float.isNaN(tickStart)) {
                        assertEquals(1f / 20f, frame.timeSeconds() - tickStart, 1e-5f, "one tick is not 0.05 s");
                    }
                    tickStart = frame.timeSeconds();
                }
                previous = frame.timeSeconds();
            }
        }
    }

    /** The time partial tick is 1 while the tick rate is frozen and drops to the residual when the freeze ends. */
    @Test
    void shaderTimeHoldsWhenTheFreezeEnds() {
        inputs.shaderTicks = 50L;
        inputs.timePartialTick = 1f;
        EffectFrameBuilder.fill(frame, inputs, inactive());
        float frozen = frame.timeSeconds();
        inputs.timePartialTick = 0.3f;
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(frozen, frame.timeSeconds());
        inputs.shaderTicks = 51L;
        inputs.timePartialTick = 0.1f;
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(EffectClock.timeSeconds(51L, 0.1f), frame.timeSeconds());
        assertTrue(frame.timeSeconds() > frozen);
    }

    @Test
    void shaderTimeWrapsAtWrapTicks() {
        inputs.shaderTicks = EffectClock.WRAP_TICKS + 7L;
        inputs.timePartialTick = 0.25f;
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(EffectClock.timeSeconds(7L, 0.25f), frame.timeSeconds());
        assertEquals(100L, frame.gameTime());
    }

    @Test
    void sizeFlagsAndFrameIndexAreSet() {
        inputs.eyesClosed = true;
        inputs.inWater = true;
        EffectFrameBuilder.fill(frame, inputs, inactive());
        long first = frame.frameIndex();
        assertEquals(854, frame.width());
        assertEquals(480, frame.height());
        assertEquals(EffectFrame.FLAG_EYES_CLOSED | EffectFrame.FLAG_IN_WATER, frame.flags());
        inputs.eyesClosed = false;
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(EffectFrame.FLAG_IN_WATER, frame.flags());
        assertEquals(first + 1, frame.frameIndex());
    }

    @Test
    void seedOverrideReplacesInputSeed() {
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(7, frame.seed());
        EffectOverrides.seed(42);
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(42, frame.seed());
        EffectOverrides.clear();
        EffectFrameBuilder.fill(frame, inputs, inactive());
        assertEquals(7, frame.seed());
    }

    @Tag("alloc")
    @Test
    void fillDoesNotAllocate() {
        AllocationProbe.assertNoAllocation("fill", () -> EffectFrameBuilder.fill(frame, inputs, active()), 20_000, 100_000);
    }
}
