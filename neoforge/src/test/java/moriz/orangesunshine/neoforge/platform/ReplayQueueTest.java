package moriz.orangesunshine.neoforge.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReplayQueueTest {
    @Test
    void notDoneBeforeTheEventFires() {
        var queue = new ReplayQueue<List<String>>("TestEvent");
        assertFalse(queue.isDone());
        queue.add(event -> event.add("a"));
        assertFalse(queue.isDone());
        assertEquals("TestEvent: not fired, 1 queued", queue.status());
    }

    @Test
    void replayAppliesTheRegistrationsInOrder() {
        var queue = new ReplayQueue<List<String>>("TestEvent");
        queue.add(event -> event.add("a"));
        queue.add(event -> event.add("b"));
        List<String> event = new ArrayList<>();
        queue.replay(event);
        assertEquals(List.of("a", "b"), event);
        assertTrue(queue.isDone());
        assertEquals("TestEvent: 2 applied", queue.status());
    }

    @Test
    void anEventWithoutRegistrationsIsDone() {
        var queue = new ReplayQueue<List<String>>("TestEvent");
        queue.replay(new ArrayList<>());
        assertTrue(queue.isDone());
    }

    @Test
    void aRegistrationQueuedAfterTheEventIsNotDone() {
        // NeoForge fires each registration event once, so this registration never reaches the game.
        var queue = new ReplayQueue<List<String>>("TestEvent");
        queue.replay(new ArrayList<>());
        queue.add(event -> event.add("late"));
        assertFalse(queue.isDone());
        assertEquals("TestEvent: 0 applied, 1 queued after the event", queue.status());
    }

    @Test
    void aFailingRegistrationStaysQueued() {
        var queue = new ReplayQueue<List<String>>("TestEvent");
        queue.add(event -> event.add("a"));
        queue.add(event -> {
            throw new IllegalStateException("broken");
        });
        queue.add(event -> event.add("c"));
        List<String> event = new ArrayList<>();
        assertThrows(IllegalStateException.class, () -> queue.replay(event));
        assertEquals(List.of("a"), event);
        assertFalse(queue.isDone());
        assertEquals("TestEvent: 1 applied, 2 queued after the event", queue.status());
    }
}
