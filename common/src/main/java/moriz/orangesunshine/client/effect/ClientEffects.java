package moriz.orangesunshine.client.effect;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

/** Owns the per-frame {@link EffectFrame}. Render thread only. */
public final class ClientEffects {
    private static final EffectFrame FRAME = new EffectFrame();
    private static final FrameInputs INPUTS = new FrameInputs();
    /** Level ticks counted since the client started. It is never reset. */
    private static long shaderTicks;

    private ClientEffects() {
    }

    /** Called once per frame at the start of {@code GameRenderer.render}. Does not allocate. */
    public static void beginFrame(Minecraft minecraft, DeltaTracker deltaTracker) {
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        RenderTarget main = minecraft.getMainRenderTarget();
        FrameInputs in = INPUTS;
        in.inWorld = player != null && level != null;
        in.player = player;
        in.gameTime = level == null ? 0L : level.getGameTime();
        in.shaderTicks = shaderTicks;
        in.partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        in.timePartialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        // Real frame delta in ticks of 50 ms (DeltaTracker.Timer msPerTick at 20 TPS), so / 20 gives seconds.
        in.frameSeconds = deltaTracker.getRealtimeDeltaTicks() / 20f;
        in.width = main.width;
        in.height = main.height;
        in.eyesClosed = player != null && player.isSleeping();
        in.inWater = player != null && player.isUnderWater();
        in.seed = player == null ? 0 : player.getUUID().hashCode();
        EffectFrameBuilder.fill(FRAME, in, ClientEffectSources.get());
    }

    /**
     * Counts one level tick for shader time. {@code ClientLevel.tickTime} calls it, so the count stops while the game
     * is paused or the tick rate is frozen, like the level time. Server time packets do not reach it.
     */
    public static void onLevelTick() {
        shaderTicks++;
    }

    /** The frame of the current render pass. Sober before the first {@link #beginFrame} call. */
    public static EffectFrame frame() {
        return FRAME;
    }
}
