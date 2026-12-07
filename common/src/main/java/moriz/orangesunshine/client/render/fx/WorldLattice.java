package moriz.orangesunshine.client.render.fx;

/**
 * World anchoring constants (library sections 1 and 4.2). {@code CameraPosFrac} wraps at {@link #WORLD_WRAP} blocks,
 * and every world-anchored period divides it, so the wrap shows no seam. A new world-anchored size must keep this
 * rule and be listed here.
 */
public final class WorldLattice {
    public static final double WORLD_WRAP = 60;
    /**
     * Mirror periods 3, 2.5 and 2 blocks (twice the symmetry tile), patterning 6, 5 and 4, colour-shift noise cells 6
     * and 4, drifting cells 0.6 and 4 (also object alteration and texture liquidation), in blocks.
     */
    public static final double[] PERIODS = {3, 2.5, 2, 6, 5, 4, 6, 4, 0.6, 4};

    private WorldLattice() {
    }
}
