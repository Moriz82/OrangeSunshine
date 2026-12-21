package moriz.orangesunshine.client.clienttest;

/**
 * Controller finding C1: {@code LightTexture.tick()} moves the block-light red flicker by a random step every client
 * tick, also while the level ticks are frozen, so two shots of a scene with block light differ. While {@link #pinned}
 * is set, the test-only {@code LightTexture} mixin of each loader (the Fabric gametest source set and the NeoForge
 * clienttest mod, neither in a release jar) holds the flicker at 0. {@link EffectScene} sets it for the scene. Test
 * code only.
 */
public final class LightPin {
    /** Read by the test-only mixins on the render thread. */
    public static volatile boolean pinned;

    private LightPin() {
    }
}
