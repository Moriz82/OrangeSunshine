package moriz.orangesunshine.client.render.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import moriz.orangesunshine.client.render.entity.DrFleurLayer.Look;
import org.junit.jupiter.api.Test;

/**
 * How {@link DrFleurLayer} draws Dr. Fleur for the viewer, as vanilla {@code LivingEntityRenderer}
 * draws the body of other mobs: normal, translucent for a viewer who sees invisible mobs (a
 * spectator), only the outline for a glowing invisible villager, or not at all.
 */
class DrFleurLayerTest {
    @Test
    void aVisibleVillagerIsDrawnNormally() {
        assertEquals(Look.NORMAL, Look.of(false, false, false));
        assertEquals(Look.NORMAL, Look.of(false, false, true));
    }

    @Test
    void anInvisibleVillagerIsTranslucentForAViewerWhoSeesInvisibleMobs() {
        assertEquals(Look.TRANSLUCENT, Look.of(true, false, false));
        assertEquals(Look.TRANSLUCENT, Look.of(true, false, true));
    }

    @Test
    void anInvisibleVillagerShowsOnlyItsOutlineWhenItGlows() {
        assertEquals(Look.OUTLINE, Look.of(true, true, true));
    }

    @Test
    void anInvisibleVillagerIsHiddenOtherwise() {
        assertEquals(Look.HIDDEN, Look.of(true, true, false));
    }
}
