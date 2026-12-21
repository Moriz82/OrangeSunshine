package moriz.orangesunshine.client.render.backend.r2;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;

import moriz.orangesunshine.client.render.backend.PassPlan;
import moriz.orangesunshine.client.render.backend.RenderStats;
import moriz.orangesunshine.client.render.backend.UberLayout;
import moriz.orangesunshine.client.render.backend.UniformTarget;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

/**
 * The R2 uniform side: the view capture math of the depth snapshot (library sections 1, 3 and 4.2) and the GPU
 * uniform buffers of the five std140 blocks. The buffers and their slices are created once, at the first use, and
 * each upload writes only the blocks the plan uses. Nothing here allocates after that.
 */
public final class R2Uniforms {
    /** {@code GameRenderer.getProjectionMatrix} near plane, in blocks. {@code FX_NEAR_PLANE} in {@code fx/common.glsl}. */
    public static final float NEAR_PLANE = 0.05f;
    /** {@code WORLD_WRAP}: every world-anchored period divides it (library section 1). */
    public static final double WORLD_WRAP = 60.0;

    private static final int USAGE = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST;
    private static final Supplier<String> WARP_LABEL = () -> "orangesunshine OsWarp";
    private static final Supplier<String> COMPOSITE_LABEL = () -> "orangesunshine OsComposite";
    private static final Supplier<String> TEMPORAL_LABEL = () -> "orangesunshine OsTemporal";
    private static final Supplier<String> LOWRES_H_LABEL = () -> "orangesunshine OsLowRes horizontal";
    private static final Supplier<String> LOWRES_V_LABEL = () -> "orangesunshine OsLowRes vertical";
    private static final Supplier<String> VIEW_LABEL = () -> "orangesunshine OsView";

    private GpuBuffer warp;
    private GpuBuffer composite;
    private GpuBuffer temporal;
    private GpuBuffer lowResH;
    private GpuBuffer lowResV;
    private GpuBuffer view;
    private GpuBufferSlice warpSlice;
    private GpuBufferSlice compositeSlice;
    private GpuBufferSlice temporalSlice;
    private GpuBufferSlice lowResHSlice;
    private GpuBufferSlice lowResVSlice;
    private GpuBufferSlice viewSlice;

    /** Creates the buffers and their slices once. {@code OsTemporal} is a 64-byte slice (15 floats plus padding). */
    void ensure(GpuDevice device) {
        if (warp != null) {
            return;
        }
        warp = device.createBuffer(WARP_LABEL, USAGE, UberLayout.WARP_SIZE);
        composite = device.createBuffer(COMPOSITE_LABEL, USAGE, UberLayout.COMPOSITE_SIZE);
        temporal = device.createBuffer(TEMPORAL_LABEL, USAGE, UberLayout.TEMPORAL_SIZE);
        lowResH = device.createBuffer(LOWRES_H_LABEL, USAGE, UberLayout.LOWRES_SIZE);
        lowResV = device.createBuffer(LOWRES_V_LABEL, USAGE, UberLayout.LOWRES_SIZE);
        view = device.createBuffer(VIEW_LABEL, USAGE, UberLayout.VIEW_SIZE);
        warpSlice = warp.slice();
        compositeSlice = composite.slice();
        temporalSlice = temporal.slice();
        lowResHSlice = lowResH.slice();
        lowResVSlice = lowResV.slice();
        viewSlice = view.slice();
    }

    /**
     * Uploads the blocks the plan {@code mask} uses: {@code OsWarp}, {@code OsComposite} and {@code OsTemporal} for
     * their passes (all three for {@code REDUCED}, never {@code OsView} or {@code OsLowRes} there), {@code OsLowRes}
     * twice (horizontal and vertical blur direction) for the quarter-resolution chain, {@code OsView} only with
     * {@code DEPTH}. The low-resolution texel size comes from the quarter-resolution target size.
     */
    void upload(CommandEncoder encoder, UniformTarget target, int mask, int quarterWidth, int quarterHeight, RenderStats stats) {
        boolean reduced = (mask & PassPlan.REDUCED) != 0;
        if (reduced || (mask & PassPlan.WARP) != 0) {
            write(encoder, warpSlice, target.buffer(UniformTarget.WARP), stats);
        }
        if (reduced || (mask & PassPlan.COMPOSITE) != 0) {
            write(encoder, compositeSlice, target.buffer(UniformTarget.COMPOSITE), stats);
        }
        if (reduced || (mask & PassPlan.TEMPORAL) != 0) {
            write(encoder, temporalSlice, target.buffer(UniformTarget.TEMPORAL), stats);
        }
        if (reduced) {
            return;
        }
        if ((mask & PassPlan.LOWRES) != 0) {
            ByteBuffer lowRes = target.buffer(UniformTarget.LOWRES);
            lowRes.putFloat(UberLayout.LowRes.INV_WIDTH, 1f / quarterWidth);
            lowRes.putFloat(UberLayout.LowRes.INV_HEIGHT, 1f / quarterHeight);
            lowRes.putFloat(UberLayout.LowRes.BLUR_DIR_X, 1f);
            lowRes.putFloat(UberLayout.LowRes.BLUR_DIR_Y, 0f);
            write(encoder, lowResHSlice, lowRes, stats);
            lowRes.putFloat(UberLayout.LowRes.BLUR_DIR_X, 0f);
            lowRes.putFloat(UberLayout.LowRes.BLUR_DIR_Y, 1f);
            write(encoder, lowResVSlice, lowRes, stats);
        }
        if ((mask & PassPlan.DEPTH) != 0) {
            write(encoder, viewSlice, target.buffer(UniformTarget.VIEW), stats);
        }
    }

    private static void write(CommandEncoder encoder, GpuBufferSlice slice, ByteBuffer data, RenderStats stats) {
        encoder.writeToBuffer(slice, data);
        stats.uploads++;
        stats.uploadBytes += data.remaining();
    }

    GpuBufferSlice warp() {
        return warpSlice;
    }

    GpuBufferSlice composite() {
        return compositeSlice;
    }

    GpuBufferSlice temporal() {
        return temporalSlice;
    }

    /** {@code OsLowRes} with the horizontal blur direction (L1, L2 and L4). */
    GpuBufferSlice lowResH() {
        return lowResHSlice;
    }

    /** {@code OsLowRes} with the vertical blur direction (L3). */
    GpuBufferSlice lowResV() {
        return lowResVSlice;
    }

    GpuBufferSlice view() {
        return viewSlice;
    }

    void close() {
        if (warp == null) {
            return;
        }
        warp.close();
        composite.close();
        temporal.close();
        lowResH.close();
        lowResV.close();
        view.close();
        warp = null;
    }

    // View capture (pure, used by the depth-snapshot hook and the unit tests).

    /**
     * The camera coordinate {@code v} floor-modulo {@link #WORLD_WRAP} in double precision, so negative coordinates
     * and far positions keep their fraction ({@code CameraPosFrac}, library section 1).
     */
    public static float posFrac(double v) {
        double r = v - Math.floor(v / WORLD_WRAP) * WORLD_WRAP;
        return (float) (r >= WORLD_WRAP ? 0.0 : r);
    }

    /**
     * Writes the camera-relative view-projection matrix the level was drawn with, {@code proj * rotation(viewRot)},
     * into {@code outVp} and its inverse into {@code outInv}. Does not allocate.
     */
    public static void captureView(Matrix4f proj, Quaternionf viewRot, Matrix4f outVp, Matrix4f outInv) {
        outVp.set(proj).rotate(viewRot);
        outVp.invert(outInv);
    }

    /**
     * Camera speed (blocks per second) and turn rate (radians per second) between two depth captures (ruling P4-R9
     * N8). They are measured only when the previous capture was the previous frame ({@code frameIndex} delta of 1)
     * and the frame time is at least {@link #MIN_FRAME_SECONDS}. Otherwise both are 0, so the first capture after a
     * sober gap measures nothing. One instance is reused. Does not allocate.
     */
    public static final class CameraMotion {
        public static final float MIN_FRAME_SECONDS = 0.002f;

        private long lastFrame = Long.MIN_VALUE;
        private double x;
        private double y;
        private double z;
        private final Quaternionf rotation = new Quaternionf();
        private float speed;
        private float turnRate;

        public void update(long frameIndex, float frameSeconds, double x, double y, double z, Quaternionfc rotation) {
            if (frameIndex - lastFrame == 1 && frameSeconds >= MIN_FRAME_SECONDS) {
                double dx = x - this.x;
                double dy = y - this.y;
                double dz = z - this.z;
                speed = (float) (Math.sqrt(dx * dx + dy * dy + dz * dz) / frameSeconds);
                // Chord formula (review I14): 4 asin(|q1 - s q2| / 2) is the rotation angle, exactly 0 for equal
                // rotations, where 2 acos(|q1 . q2|) is not, because a float quaternion is not exactly unit length.
                Quaternionf r = this.rotation;
                double s = r.x * rotation.x() + r.y * rotation.y() + r.z * rotation.z() + r.w * rotation.w() < 0 ? -1 : 1;
                double ex = r.x - s * rotation.x();
                double ey = r.y - s * rotation.y();
                double ez = r.z - s * rotation.z();
                double ew = r.w - s * rotation.w();
                double chord = Math.sqrt(ex * ex + ey * ey + ez * ez + ew * ew);
                turnRate = (float) (4.0 * Math.asin(Math.min(1.0, chord / 2.0)) / frameSeconds);
            } else {
                speed = 0f;
                turnRate = 0f;
            }
            lastFrame = frameIndex;
            this.x = x;
            this.y = y;
            this.z = z;
            this.rotation.set(rotation);
        }

        public float speed() {
            return speed;
        }

        public float turnRate() {
            return turnRate;
        }
    }
}
