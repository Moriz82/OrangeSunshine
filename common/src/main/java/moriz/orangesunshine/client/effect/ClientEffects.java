package moriz.orangesunshine.client.effect;

import java.util.function.Consumer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import moriz.orangesunshine.client.PSClientConfig;
import moriz.orangesunshine.client.render.backend.DrugRenderBackend;
import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.PassPlanner;
import moriz.orangesunshine.client.render.backend.QualityMode;
import moriz.orangesunshine.client.render.backend.r2.R2Backend;
import moriz.orangesunshine.client.render.backend.r2.R2Uniforms;
import moriz.orangesunshine.client.render.fx.BreatheTarget;
import moriz.orangesunshine.client.render.fx.WarpModules;
import moriz.orangesunshine.effect.Effects;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Owns the per-frame {@link EffectFrame}, its {@link PassPlan} and the render backend, and connects them to the
 * {@code GameRenderer} hooks. Render thread only.
 */
public final class ClientEffects {
    private static final EffectFrame FRAME = new EffectFrame();
    private static final FrameInputs INPUTS = new FrameInputs();
    private static final PassPlan PLAN = new PassPlan();
    private static final R2Backend BACKEND = new R2Backend();
    private static final R2Uniforms.CameraMotion MOTION = new R2Uniforms.CameraMotion();
    /** Level ticks counted since the client started. It is never reset. */
    private static long shaderTicks;
    /** The sum of {@code frameSeconds} over every frame, for the client test settle (Task 6 review minor 3). */
    private static double elapsedFrameSeconds;

    /** The test readback hook ({@link #setAfterPostHook}), null in release runs. */
    private static volatile Consumer<RenderTarget> afterPostHook;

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
        PSClientConfig.Visual visual = PSClientConfig.getConfig().visual;
        WarpModules.configure(visual.doHeatDistortion,
                visual.doWaterDistortion && !visual.debugDisableUnderwaterDistortion);
        EffectFrameBuilder.fill(FRAME, in, ClientEffectSources.get());
        elapsedFrameSeconds += FRAME.frameSeconds();
        if (BACKEND.warmUpFailed() && !FRAME.isSober()) {
            BACKEND.retryWarmUp();
        }
        BACKEND.stats().beginFrame();
        // An invalid pipeline runs no screen pass until a reload or the retry compiles all seven (ruling P4-R9 N9).
        PassPlanner.plan(FRAME, BACKEND.warmUpFailed() ? QualityMode.OFF : QualityMode.FULL, PLAN);
    }

    /**
     * The depth-snapshot hook: the view the level was drawn with. Runs only when the plan uses depth, so a sober frame
     * and a frame without a depth term do nothing. Speed and turn rate are measured between captures of consecutive
     * frames only (ruling P4-R9 N8). Does not allocate.
     */
    public static void captureView(Matrix4f projection, Quaternionf viewRotation, Vec3 camera, float farPlane) {
        if ((PLAN.mask() & PassPlan.DEPTH) == 0) {
            return;
        }
        R2Uniforms.captureView(projection, viewRotation, FRAME.viewProj(), FRAME.invViewProj());
        FRAME.cameraPosFrac().set(R2Uniforms.posFrac(camera.x), R2Uniforms.posFrac(camera.y), R2Uniforms.posFrac(camera.z));
        MOTION.update(FRAME.frameIndex(), FRAME.frameSeconds(), camera.x, camera.y, camera.z, viewRotation);
        FRAME.setView(farPlane, MOTION.speed(), MOTION.turnRate());
    }

    /** True while the warp pass of this frame reads the depth of the level. Known from {@link #beginFrame} on. */
    public static boolean warpReadsDepth() {
        int needed = PassPlan.WARP | PassPlan.DEPTH;
        return (PLAN.mask() & needed) == needed;
    }

    /** Copies the level depth, and for the warp pass its colour, before the hand is drawn, when the plan uses depth. */
    public static void captureDepth() {
        BACKEND.captureDepth(FRAME, PLAN);
    }

    /** Runs the screen passes after the level and the vanilla post chain, before the GUI. */
    public static void renderPost() {
        BACKEND.render(FRAME, PLAN);
        Consumer<RenderTarget> hook = afterPostHook;
        if (hook != null) {
            hook.accept(Minecraft.getInstance().getMainRenderTarget());
        }
    }

    /** Called at the end of every client tick. Counts the ticks without a screen pass for the target release. */
    public static void onClientTick() {
        if (PLAN.isEmpty()) {
            BACKEND.tickSober();
        }
        INPUTS.crosshairDistance = crosshairDistance(Minecraft.getInstance());
    }

    /**
     * Ruling P4-R15 (3): the distance in blocks from the camera to the block under the crosshair, at most
     * {@link BreatheTarget#MAX_DISTANCE}, sampled only while {@code object_activation} is on. NaN otherwise. The shader
     * compares it with the view depth, so the ray starts at the camera and not at the eye, which differ in third
     * person (ruling P4-R21, N4). Runs in the client tick, so the ray cast stays out of the render path.
     */
    private static float crosshairDistance(Minecraft client) {
        Camera camera = client.gameRenderer.getMainCamera();
        if (client.level == null || client.player == null || !camera.isInitialized()
                || FRAME.get(Effects.OBJECT_ACTIVATION) <= 0f) {
            return Float.NaN;
        }
        Vec3 from = camera.position();
        Vec3 to = from.add(new Vec3(camera.forwardVector()).scale(BreatheTarget.MAX_DISTANCE));
        HitResult hit = client.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, client.player));
        return hit.getType() == HitResult.Type.MISS ? BreatheTarget.MAX_DISTANCE : (float) hit.getLocation().distanceTo(from);
    }

    /**
     * Counts one level tick for shader time. {@code ClientLevel.tickTime} calls it, so the count stops while the game
     * is paused or the tick rate is frozen, like the level time. Server time packets do not reach it.
     */
    public static void onLevelTick() {
        shaderTicks++;
    }

    /**
     * Sets the test hook that runs after the screen passes, before the GUI (the client test readback). Release runs
     * never set it, so main code does not refer to the test package (the release jar leaves it out).
     */
    public static void setAfterPostHook(Consumer<RenderTarget> hook) {
        afterPostHook = hook;
    }

    /** The sum of {@link EffectFrame#frameSeconds()} over every frame since the client started. */
    public static double elapsedFrameSeconds() {
        return elapsedFrameSeconds;
    }

    /** The frame of the current render pass. Sober before the first {@link #beginFrame} call. */
    public static EffectFrame frame() {
        return FRAME;
    }

    /** The screen passes of the current frame. Empty before the first {@link #beginFrame} call. */
    public static PassPlan plan() {
        return PLAN;
    }

    public static DrugRenderBackend backend() {
        return BACKEND;
    }
}
