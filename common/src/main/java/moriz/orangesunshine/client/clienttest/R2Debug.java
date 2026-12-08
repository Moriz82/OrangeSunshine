package moriz.orangesunshine.client.clienttest;

import java.util.OptionalInt;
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
import net.minecraft.client.renderer.RenderPipelines;

/**
 * GPU readback for the client tests (Plan 4 Task 7): the hand mask, where the main depth at post time is below 1.
 * It reads back only when {@link #enabled()}, which the client test runs switch on with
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

    private R2Debug() {
    }

    /** True when the client test run allows GPU readback. False by default. */
    public static boolean enabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    /** Reads the hand mask back after the next post hook. */
    public static void requestReadback() {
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

    /** Called after the screen passes. Draws the mask and starts the readback when one was requested. */
    public static void afterPost(RenderTarget main) {
        if (!requested || !enabled()) {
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
