package moriz.orangesunshine.neoforge.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@link RendererLayers} with a {@link StringBuilder} as the renderer: a layer appends its name. */
class RendererLayersTest {
    private static RendererLayers<StringBuilder> layers(String... names) {
        RendererLayers<StringBuilder> layers = new RendererLayers<>("TestLayers", StringBuilder.class);
        for (String name : names) {
            layers.add(renderer -> renderer.append(name));
        }
        return layers;
    }

    @Test
    void notDoneBeforeTheEventFires() {
        RendererLayers<StringBuilder> layers = layers("a");
        assertFalse(layers.isDone());
        assertEquals("TestLayers: not fired, 1 registered", layers.status());
    }

    @Test
    void addsEveryLayerToTheRenderer() {
        RendererLayers<StringBuilder> layers = layers("a", "b");
        StringBuilder renderer = new StringBuilder();
        layers.apply(renderer);
        assertEquals("ab", renderer.toString());
        assertTrue(layers.isDone());
        assertEquals("TestLayers: 2 added", layers.status());
    }

    @Test
    void addsTheLayersAgainToTheRendererOfEveryReload() {
        RendererLayers<StringBuilder> layers = layers("a");
        StringBuilder first = new StringBuilder();
        StringBuilder second = new StringBuilder();
        layers.apply(first);
        layers.apply(second);
        assertEquals("a", first.toString());
        assertEquals("a", second.toString());
        assertTrue(layers.isDone());
    }

    @Test
    void aRendererOfAnotherClassGetsNoLayer() {
        // Another mod can replace the villager renderer with a class that is not a VillagerRenderer.
        RendererLayers<StringBuilder> layers = layers("a");
        layers.apply("not a StringBuilder");
        assertFalse(layers.isDone());
        assertEquals("TestLayers: the renderer is java.lang.String, 1 not added", layers.status());
    }

    @Test
    void aMissingRendererIsNotDone() {
        RendererLayers<StringBuilder> layers = layers("a");
        layers.apply(null);
        assertFalse(layers.isDone());
        assertEquals("TestLayers: no renderer, 1 not added", layers.status());
    }

    @Test
    void aLayerRegisteredAfterTheEventIsNotDoneUntilTheNextReload() {
        RendererLayers<StringBuilder> layers = layers("a");
        layers.apply(new StringBuilder());
        layers.add(renderer -> renderer.append("late"));
        assertFalse(layers.isDone());
        assertEquals("TestLayers: 1 added, 1 registered after the event", layers.status());
        StringBuilder next = new StringBuilder();
        layers.apply(next);
        assertEquals("alate", next.toString());
        assertTrue(layers.isDone());
    }
}
