package moriz.orangesunshine.client.clienttest;

import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.effect.ClientEffects;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * GPU readback for the client tests (Plan 4 Task 7): the hand mask, where the main depth at post time is below 1,
 * and (Task 8) a per-frame colour recording that also moves the camera between frames ({@link FrameRecorder}). It
 * reads back only when {@link #enabled()}, which the client test runs switch on with
 * {@code -Dorangesunshine.clientTest.readback=true}, so a release build never reads back. Render thread only.
 */
public final class R2Debug {
    public static final String PROPERTY = "orangesunshine.clientTest.readback";

    private static final RenderPipeline HAND_MASK = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
            .withLocation(OrangeSunshine.id("pipeline/debug_hand_mask"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(OrangeSunshine.id("debug/hand_mask"))
            .withSampler("HandDepthSampler")
            .build();
    private static final Supplier<String> LABEL = () -> "orangesunshine hand mask readback";
    /** The share samples every 4th pixel in x and y: the quarter-resolution grid of the backend. */
    private static final int STEP = 4;

    private static boolean requested;
    private static boolean done;
    private static float share;
    private static byte[] mask = new byte[0];
    private static int maskWidth;
    private static int maskHeight;
    private static FrameRecorder recorder;
    private static int recorderStep;
    private static int pendingFrames;

    /**
     * A per-frame recording: before each recorded frame {@link #beforeFrame} prepares it (moves the camera, sets an
     * override), and after its screen passes {@link #onFrame} gets its colour. Both run on the render thread.
     */
    public interface FrameRecorder {
        /**
         * Prepares frame {@code step}. {@code frameSeconds} is the duration of the previous frame (0 for step 0).
         * Returns false to end the recording before that frame.
         */
        boolean beforeFrame(int step, float frameSeconds);

        /** The colour of frame {@code step} after the screen passes, before the GUI. */
        void onFrame(int step, Image image);
    }

    /** Starts {@code r} on the client thread: step 0 is prepared now and drawn by the next frame. */
    public static void startRecording(FrameRecorder r) {
        if (!enabled()) {
            throw new IllegalStateException("the frame recording needs -D" + PROPERTY + "=true");
        }
        ClientEffects.setAfterPostHook(R2Debug::afterPost);
        recorderStep = 0;
        recorder = r.beforeFrame(0, 0f) ? r : null;
    }

    /** True when no recording runs and every recorded frame has been read back. */
    public static boolean recordingDone() {
        return recorder == null && pendingFrames == 0;
    }

    private R2Debug() {
    }

    /** True when the client test run allows GPU readback. False by default. */
    public static boolean enabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    /** Reads the hand mask back after the next post hook. */
    public static void requestReadback() {
        ClientEffects.setAfterPostHook(R2Debug::afterPost);
        requested = true;
        done = false;
    }

    public static boolean readbackDone() {
        return done;
    }

    /** The share of quarter-resolution pixels the hand covers in the last readback. */
    public static float handMaskShare() {
        return share;
    }

    /**
     * The hand mask of the last readback at full resolution, row by row from the top left, 1 for the hand. The array
     * is reused while the size stays the same.
     */
    public static byte[] handMask() {
        return mask;
    }

    public static int maskWidth() {
        return maskWidth;
    }

    public static int maskHeight() {
        return maskHeight;
    }

    /**
     * The {@link ClientEffects#setAfterPostHook} hook that {@link #startRecording} and {@link #requestReadback} set, so
     * the release code never refers to this class. Called after the screen passes. Reads the colour of a recorded frame back and prepares the next one, and draws
     * the hand mask and starts its readback when one was requested.
     */
    public static void afterPost(RenderTarget main) {
        if (!enabled()) {
            return;
        }
        if (recorder != null) {
            FrameRecorder r = recorder;
            int step = recorderStep;
            readColour(main, image -> r.onFrame(step, image));
            recorderStep = step + 1;
            if (!r.beforeFrame(recorderStep, ClientEffects.frame().frameSeconds())) {
                recorder = null;
            }
        }
        if (!requested) {
            return;
        }
        requested = false;
        GpuDevice device = RenderSystem.getDevice();
        int w = main.width;
        int h = main.height;
        GpuTexture texture = device.createTexture("orangesunshine hand mask", GpuTexture.USAGE_RENDER_ATTACHMENT
                | GpuTexture.USAGE_COPY_SRC, TextureFormat.RGBA8, w, h, 1, 1);
        GpuTextureView view = device.createTextureView(texture);
        GpuBuffer buffer = device.createBuffer(LABEL, GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) w * h * 4);
        CommandEncoder encoder = device.createCommandEncoder();
        try (RenderPass pass = encoder.createRenderPass(LABEL, view, OptionalInt.of(0))) {
            pass.setPipeline(HAND_MASK);
            pass.bindTexture("HandDepthSampler", main.getDepthTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
        encoder.copyTextureToBuffer(texture, buffer, 0L, () -> {
            try (GpuBuffer.MappedView mapped = encoder.mapBuffer(buffer, true, false)) {
                read(mapped, w, h);
            } finally {
                view.close();
                texture.close();
                buffer.close();
                done = true;
            }
        }, 0);
    }

    /** Copies the main colour into a buffer and hands it to {@code sink} as an {@link Image} once the GPU is done. */
    private static void readColour(RenderTarget main, Consumer<Image> sink) {
        GpuDevice device = RenderSystem.getDevice();
        int w = main.width;
        int h = main.height;
        GpuBuffer buffer = device.createBuffer(LABEL, GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) w * h * 4);
        CommandEncoder encoder = device.createCommandEncoder();
        pendingFrames++;
        encoder.copyTextureToBuffer(main.getColorTexture(), buffer, 0L, () -> {
            try (GpuBuffer.MappedView mapped = encoder.mapBuffer(buffer, true, false)) {
                int[] argb = new int[w * h];
                for (int y = 0; y < h; y++) {
                    // GL rows start at the bottom.
                    int row = (h - 1 - y) * w;
                    for (int x = 0; x < w; x++) {
                        int i = (row + x) * 4;
                        int r = mapped.data().get(i) & 0xFF;
                        int g = mapped.data().get(i + 1) & 0xFF;
                        int b = mapped.data().get(i + 2) & 0xFF;
                        argb[y * w + x] = 0xFF000000 | r << 16 | g << 8 | b;
                    }
                }
                sink.accept(new Image(w, h, argb));
            } finally {
                buffer.close();
                pendingFrames--;
            }
        }, 0);
    }

    private static void read(GpuBuffer.MappedView mapped, int w, int h) {
        if (mask.length != w * h) {
            mask = new byte[w * h];
        }
        maskWidth = w;
        maskHeight = h;
        int covered = 0;
        int samples = 0;
        for (int y = 0; y < h; y++) {
            // GL rows start at the bottom.
            int row = (h - 1 - y) * w;
            for (int x = 0; x < w; x++) {
                boolean hand = (mapped.data().get((row + x) * 4) & 0xFF) > 127;
                mask[y * w + x] = (byte) (hand ? 1 : 0);
                if (x % STEP == 0 && y % STEP == 0) {
                    samples++;
                    if (hand) {
                        covered++;
                    }
                }
            }
        }
        share = samples == 0 ? 0f : covered / (float) samples;
    }
}
