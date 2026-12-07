package moriz.orangesunshine.client.render.backend;

/**
 * The screen passes of one frame (library section 2). One instance is reused, and only {@link PassPlanner} writes
 * it. Every read is allocation free.
 */
public final class PassPlan {
    /** F1 {@code os_warp}. */
    public static final int WARP = 1;
    /** The quarter-resolution chain L1 to L3. */
    public static final int LOWRES = 2;
    /** L4 {@code os_after} (after images). Set only together with {@link #LOWRES}. */
    public static final int AFTER = 4;
    /** F2 {@code os_composite}. */
    public static final int COMPOSITE = 8;
    /** F3 {@code os_temporal} and its history copy. */
    public static final int TEMPORAL = 16;
    /** The depth snapshot and the {@code OsView} block. */
    public static final int DEPTH = 32;
    /** The single {@code os_composite_reduced} pass. It reads {@code OsWarp}, {@code OsComposite} and {@code OsTemporal}. */
    public static final int REDUCED = 64;

    /** Full-resolution passes. */
    static final int FULL_RES = WARP | COMPOSITE | TEMPORAL;

    private int mask;

    public int mask() {
        return mask;
    }

    /** Full-resolution passes: F1, F2 and F3 in {@code FULL}, the one reduced pass in {@code REDUCED}. */
    public int fullResPasses() {
        if ((mask & REDUCED) != 0) {
            return 1;
        }
        return Integer.bitCount(mask & FULL_RES);
    }

    /** Quarter-resolution passes: L1, L2 and L3 for the chain, plus L4 for after images. */
    public int lowResPasses() {
        if ((mask & LOWRES) == 0) {
            return 0;
        }
        return (mask & AFTER) != 0 ? 4 : 3;
    }

    /**
     * True when one full-resolution pass runs. That pass reads and writes the main target, so the main target is copied
     * to a scratch target first (library section 2).
     */
    public boolean copyMainFirst() {
        return fullResPasses() == 1;
    }

    /** True when no screen pass runs. */
    public boolean isEmpty() {
        return mask == 0;
    }

    /** Full-resolution passes plus 1/16 per quarter-resolution pass. The spec target is at most 4. */
    public float fullScreenEquivalent() {
        return fullResPasses() + lowResPasses() / 16f;
    }

    void set(int mask) {
        this.mask = mask;
    }
}
