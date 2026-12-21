package moriz.orangesunshine.client.render.backend;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import moriz.orangesunshine.client.render.fx.BreatheTarget;
import moriz.orangesunshine.client.render.fx.PhaseClocks;
import moriz.orangesunshine.client.render.fx.SizeLevels;
import moriz.orangesunshine.client.render.fx.WorldAnchorGuard;
import org.joml.Matrix4fc;

/**
 * The five std140 uniform blocks of a frame as direct {@link ByteBuffer}s in native order, allocated once. Writes
 * use absolute offsets only, so no buffer position ever moves. Each shared uniform combines its writers with the
 * operation library section 1 lists for it. It does not allocate after construction.
 */
public final class UniformTarget {
    /** Block ids. Qualify them ({@code UniformTarget.COMPOSITE}), because {@code PassPlan.COMPOSITE} is a mask bit. */
    public static final int WARP = 0;
    public static final int COMPOSITE = 1;
    public static final int TEMPORAL = 2;
    public static final int LOWRES = 3;
    public static final int VIEW = 4;
    public static final int BLOCKS = 5;

    private static final int[] SIZES = {UberLayout.WARP_SIZE, UberLayout.COMPOSITE_SIZE, UberLayout.TEMPORAL_SIZE,
            UberLayout.LOWRES_SIZE, UberLayout.VIEW_SIZE};

    private final ByteBuffer[] buffers = new ByteBuffer[BLOCKS];
    /** One bit per float slot: set when a writer wrote the slot since the last clear. Every block has at most 128 floats. */
    private final long[][] written = new long[BLOCKS][2];
    private final PhaseClocks clocks = new PhaseClocks();
    private final SizeLevels sizeLevels = new SizeLevels();
    private final WorldAnchorGuard guard = new WorldAnchorGuard();
    private final BreatheTarget breatheTarget = new BreatheTarget();
    /** The packer's reused plan. */
    final PassPlan plan = new PassPlan();
    private int writes;

    public UniformTarget() {
        for (int block = 0; block < BLOCKS; block++) {
            buffers[block] = ByteBuffer.allocateDirect(SIZES[block]).order(ByteOrder.nativeOrder());
        }
    }

    /** The packer's one clock instance. Modules request their rates here. */
    public PhaseClocks clocks() {
        return clocks;
    }

    /** The packer's one size-level instance. Modules step their size levels here. */
    public SizeLevels sizeLevels() {
        return sizeLevels;
    }

    /** The packer's one world-anchor guard. World-anchored modules fade under camera motion here. */
    public WorldAnchorGuard guard() {
        return guard;
    }

    /** The packer's one object-activation target. */
    public BreatheTarget breatheTarget() {
        return breatheTarget;
    }

    /** The buffer of {@code block}, position 0, limit and capacity the block size. */
    public ByteBuffer buffer(int block) {
        return buffers[block];
    }

    /** Replaces the value. */
    public void set(int block, int offset, float v) {
        buffers[block].putFloat(offset, v);
        mark(block, offset);
    }

    /** Adds to the value (sum combine: saturation, sharpen, contrast gain - 1). */
    public void add(int block, int offset, float v) {
        ByteBuffer b = buffers[block];
        b.putFloat(offset, b.getFloat(offset) + v);
        mark(block, offset);
    }

    /** Keeps the larger value ({@code max} combine of amounts). */
    public void max(int block, int offset, float v) {
        ByteBuffer b = buffers[block];
        if (!isWritten(block, offset) || v > b.getFloat(offset)) {
            b.putFloat(offset, v);
        }
        mark(block, offset);
    }

    /** Keeps the value with the larger absolute value, sign kept ({@code TwistAmount}, spin rates). */
    public void maxAbs(int block, int offset, float v) {
        ByteBuffer b = buffers[block];
        if (!isWritten(block, offset) || Math.abs(v) > Math.abs(b.getFloat(offset))) {
            b.putFloat(offset, v);
        }
        mark(block, offset);
    }

    /** Keeps the smaller value over the writers. The first write sets it, so the cleared 0 never wins. */
    public void min(int block, int offset, float v) {
        ByteBuffer b = buffers[block];
        if (!isWritten(block, offset) || v < b.getFloat(offset)) {
            b.putFloat(offset, v);
        }
        mark(block, offset);
    }

    /** Writes {@code m} column-major as a std140 {@code mat4} at {@code offset}. */
    public void setMatrix(int block, int offset, Matrix4fc m) {
        m.get(offset, buffers[block]);
        for (int slot = 0; slot < 16; slot++) {
            setBit(block, (offset >> 2) + slot);
        }
        writes++;
    }

    /** The current value. */
    public float get(int block, int offset) {
        return buffers[block].getFloat(offset);
    }

    /** True when a writer wrote the float at {@code offset} since the last {@link #clearAll()}. */
    public boolean isWritten(int block, int offset) {
        int slot = offset >> 2;
        return (written[block][slot >> 6] & (1L << (slot & 63))) != 0;
    }

    /** Zeroes every block and forgets every write. Phase clocks, size levels and the guard keep their state. */
    public void clearAll() {
        for (int block = 0; block < BLOCKS; block++) {
            ByteBuffer b = buffers[block];
            for (int offset = 0; offset < SIZES[block]; offset += 8) {
                b.putLong(offset, 0L);
            }
            written[block][0] = 0L;
            written[block][1] = 0L;
        }
        writes = 0;
    }

    /** Write calls since the last {@link #clearAll()}. A sober frame makes none. */
    public int writesSinceClear() {
        return writes;
    }

    private void mark(int block, int offset) {
        setBit(block, offset >> 2);
        writes++;
    }

    private void setBit(int block, int slot) {
        written[block][slot >> 6] |= 1L << (slot & 63);
    }
}
