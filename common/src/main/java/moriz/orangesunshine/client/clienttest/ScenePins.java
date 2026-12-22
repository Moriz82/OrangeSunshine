package moriz.orangesunshine.client.clienttest;

/**
 * Parts of a frame that the independence checks of ruling P4-R25 hold still. The test-only mixins of each loader (the
 * Fabric gametest source set and the NeoForge clienttest mod, neither in a release jar) read them on the render thread.
 * Test code only.
 */
public final class ScenePins {
    /** The swing progress of every hand, 0 at rest and 0.5 at the middle of a swing. NaN leaves it to the game. */
    public static volatile float swing = Float.NaN;
    /** While set, {@code DepthSnap} keeps its content: a block outline drawn from then on is in the colour only. */
    public static volatile boolean keepDepth;

    private ScenePins() {
    }
}
