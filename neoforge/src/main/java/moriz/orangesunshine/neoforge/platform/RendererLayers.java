package moriz.orangesunshine.neoforge.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

/**
 * The render layers for one entity renderer class. NeoForge fires
 * {@code EntityRenderersEvent.AddLayers} at every resource reload, with new renderers, so
 * {@link #apply} adds every layer each time instead of once like a {@link ReplayQueue}. A
 * renderer of another class, for example one that another mod put in its place, gets no layer.
 * {@link #isDone()} is true only when the last event had a renderer of the expected class and
 * every layer was added to it.
 */
final class RendererLayers<R> {
    private final String name;
    private final Class<R> rendererClass;
    private final List<Consumer<R>> layers = new ArrayList<>();
    private boolean fired;
    private int added;
    @Nullable
    private String otherRenderer;

    RendererLayers(String name, Class<R> rendererClass) {
        this.name = name;
        this.rendererClass = rendererClass;
    }

    synchronized void add(Consumer<R> layer) {
        layers.add(layer);
    }

    /** Adds every layer to {@code renderer} if it is an {@code R}. A layer that throws stops the ones after it. */
    synchronized void apply(@Nullable Object renderer) {
        fired = true;
        added = 0;
        if (!rendererClass.isInstance(renderer)) {
            otherRenderer = renderer == null ? "" : renderer.getClass().getName();
            return;
        }
        otherRenderer = null;
        R target = rendererClass.cast(renderer);
        for (Consumer<R> layer : List.copyOf(layers)) {
            layer.accept(target);
            added++;
        }
    }

    synchronized boolean isDone() {
        return fired && otherRenderer == null && added == layers.size();
    }

    /** For example "AddLayers villager: 1 added". */
    synchronized String status() {
        if (!fired) {
            return name + ": not fired, " + layers.size() + " registered";
        }
        if (otherRenderer != null) {
            String renderer = otherRenderer.isEmpty() ? "no renderer" : "the renderer is " + otherRenderer;
            return name + ": " + renderer + ", " + layers.size() + " not added";
        }
        if (added == layers.size()) {
            return name + ": " + added + " added";
        }
        return name + ": " + added + " added, " + (layers.size() - added) + " registered after the event";
    }
}
