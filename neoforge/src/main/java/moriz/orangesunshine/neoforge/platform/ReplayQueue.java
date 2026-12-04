package moriz.orangesunshine.neoforge.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The client registrations for one NeoForge registration event. They wait in the queue until the
 * event fires, and {@link #replay} applies them. NeoForge fires each of these events once, so a
 * registration that is queued after the event, or that throws, never reaches the game.
 * {@link #isDone()} is true only when the event fired and every registration was applied.
 */
final class ReplayQueue<E> {
    private final String event;
    private final List<Consumer<E>> queued = new ArrayList<>();
    private int applied;
    private boolean fired;

    ReplayQueue(String event) {
        this.event = event;
    }

    synchronized void add(Consumer<E> registration) {
        queued.add(registration);
    }

    /** Applies the queued registrations in order. A registration that throws stays queued with the ones after it. */
    synchronized void replay(E target) {
        fired = true;
        while (!queued.isEmpty()) {
            queued.getFirst().accept(target);
            queued.removeFirst();
            applied++;
        }
    }

    synchronized boolean isDone() {
        return fired && queued.isEmpty();
    }

    /** For example "RegisterParticleProvidersEvent: 12 applied". */
    synchronized String status() {
        if (!fired) {
            return event + ": not fired, " + queued.size() + " queued";
        }
        if (queued.isEmpty()) {
            return event + ": " + applied + " applied";
        }
        return event + ": " + applied + " applied, " + queued.size() + " queued after the event";
    }
}
