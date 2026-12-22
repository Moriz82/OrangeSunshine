package moriz.orangesunshine.client.render.backend.r2;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;


/**
 * The persistent render targets of the R2 backend (library section 2): the full-resolution ping-pong pair W and C,
 * the {@code History} frame of F3, the snapshots {@code DepthSnap} and {@code SceneSnap} of the level before the hand is
 * drawn, the quarter-resolution pair QA and QB, and the after-image pair AfterA and AfterB. They are created at the first drugged frame, recreated when the main target
 * changes size, and released after a sober stretch. History and the after-image targets start cleared.
 */
public final class R2Targets {
    /** Render attachment, sampled, copy source and copy destination, as the vanilla main target. */
    private static final int USAGE = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING
            | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST;
    private static final int CLEAR = 0;

    private int width;
    private int height;
    private int quarterWidth;
    private int quarterHeight;
    private boolean alive;

    private GpuTexture w;
    private GpuTexture c;
    private GpuTexture history;
    private GpuTexture depthSnap;
    private GpuTexture sceneSnap;
    private GpuTexture qa;
    private GpuTexture qb;
    private GpuTexture afterA;
    private GpuTexture afterB;
    private GpuTextureView wView;
    private GpuTextureView cView;
    private GpuTextureView historyView;
    private GpuTextureView depthSnapView;
    private GpuTextureView sceneSnapView;
    private GpuTextureView qaView;
    private GpuTextureView qbView;
    private GpuTextureView afterAView;
    private GpuTextureView afterBView;
    /** True when AfterA holds the latest after image. */
    private boolean afterAIsLatest;

    /** The quarter-resolution size of a full-resolution size: one texel per 4 by 4 pixels, at least 1. */
    public static int quarter(int size) {
        return Math.max(1, (size + 3) / 4);
    }

    /**
     * Creates the targets at {@code w} by {@code h}, or recreates all of them when the size changed. Does nothing when
     * they exist at that size.
     */
    public void ensure(int w, int h) {
        if (alive && w == width && h == height) {
            return;
        }
        release();
        GpuDevice device = RenderSystem.getDevice();
        width = w;
        height = h;
        quarterWidth = quarter(w);
        quarterHeight = quarter(h);
        this.w = device.createTexture("orangesunshine W", USAGE, TextureFormat.RGBA8, w, h, 1, 1);
        c = device.createTexture("orangesunshine C", USAGE, TextureFormat.RGBA8, w, h, 1, 1);
        history = device.createTexture("orangesunshine History", USAGE, TextureFormat.RGBA8, w, h, 1, 1);
        depthSnap = device.createTexture("orangesunshine DepthSnap", USAGE, TextureFormat.DEPTH32, w, h, 1, 1);
        sceneSnap = device.createTexture("orangesunshine SceneSnap", USAGE, TextureFormat.RGBA8, w, h, 1, 1);
        qa = device.createTexture("orangesunshine QA", USAGE, TextureFormat.RGBA8, quarterWidth, quarterHeight, 1, 1);
        qb = device.createTexture("orangesunshine QB", USAGE, TextureFormat.RGBA8, quarterWidth, quarterHeight, 1, 1);
        afterA = device.createTexture("orangesunshine AfterA", USAGE, TextureFormat.RGBA8, quarterWidth, quarterHeight, 1, 1);
        afterB = device.createTexture("orangesunshine AfterB", USAGE, TextureFormat.RGBA8, quarterWidth, quarterHeight, 1, 1);
        wView = device.createTextureView(this.w);
        cView = device.createTextureView(c);
        historyView = device.createTextureView(history);
        depthSnapView = device.createTextureView(depthSnap);
        sceneSnapView = device.createTextureView(sceneSnap);
        qaView = device.createTextureView(qa);
        qbView = device.createTextureView(qb);
        afterAView = device.createTextureView(afterA);
        afterBView = device.createTextureView(afterB);
        CommandEncoder encoder = device.createCommandEncoder();
        encoder.clearColorTexture(history, CLEAR);
        encoder.clearColorTexture(afterA, CLEAR);
        encoder.clearColorTexture(afterB, CLEAR);
        encoder.clearColorTexture(qa, CLEAR);
        encoder.clearDepthTexture(depthSnap, 1.0);
        encoder.clearColorTexture(sceneSnap, CLEAR);
        afterAIsLatest = true;
        alive = true;
    }

    /** Closes every target. The next {@link #ensure} creates them again. */
    public void release() {
        if (!alive) {
            return;
        }
        alive = false;
        wView.close();
        cView.close();
        historyView.close();
        depthSnapView.close();
        sceneSnapView.close();
        qaView.close();
        qbView.close();
        afterAView.close();
        afterBView.close();
        w.close();
        c.close();
        history.close();
        depthSnap.close();
        sceneSnap.close();
        qa.close();
        qb.close();
        afterA.close();
        afterB.close();
        width = 0;
        height = 0;
    }

    public boolean alive() {
        return alive;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    int quarterWidth() {
        return quarterWidth;
    }

    int quarterHeight() {
        return quarterHeight;
    }

    /** Copies the main depth into {@code DepthSnap} (before the hand is drawn). */
    void snapshotDepth(CommandEncoder encoder, RenderTarget main) {
        encoder.copyTextureToTexture(main.getDepthTexture(), depthSnap, 0, 0, 0, 0, 0, width, height);
    }

    /** Copies the main colour into {@code SceneSnap} (before the hand is drawn): the picture behind the hand. */
    void snapshotScene(CommandEncoder encoder, RenderTarget main) {
        encoder.copyTextureToTexture(main.getColorTexture(), sceneSnap, 0, 0, 0, 0, 0, width, height);
    }

    GpuTexture w() {
        return w;
    }

    GpuTextureView wView() {
        return wView;
    }

    GpuTextureView cView() {
        return cView;
    }

    GpuTexture history() {
        return history;
    }

    GpuTextureView historyView() {
        return historyView;
    }

    GpuTextureView depthSnapView() {
        return depthSnapView;
    }

    GpuTextureView sceneSnapView() {
        return sceneSnapView;
    }

    GpuTextureView qaView() {
        return qaView;
    }

    GpuTextureView qbView() {
        return qbView;
    }

    /** The after image of the previous frame, read by L4. */
    GpuTextureView afterLatest() {
        return afterAIsLatest ? afterAView : afterBView;
    }

    /** The after-image target L4 writes this frame. */
    GpuTextureView afterNext() {
        return afterAIsLatest ? afterBView : afterAView;
    }

    /** After L4: the target it wrote becomes the latest. */
    void swapAfter() {
        afterAIsLatest = !afterAIsLatest;
    }
}
