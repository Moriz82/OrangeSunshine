package moriz.orangesunshine.client.render.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.test.AllocationProbe;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RenderStatsTest {
    @Test
    void beginFrameKeepsTheLastFrameAndStartsAtZero() {
        RenderStats stats = new RenderStats();
        stats.passes = 3;
        stats.lowResPasses = 4;
        stats.uploads = 5;
        stats.uploadBytes = 800;
        stats.copies = 2;
        stats.targetsAlive = true;
        stats.beginFrame();
        RenderStats last = stats.lastFrame();
        assertEquals(3, last.passes);
        assertEquals(4, last.lowResPasses);
        assertEquals(5, last.uploads);
        assertEquals(800, last.uploadBytes);
        assertEquals(2, last.copies);
        assertTrue(last.targetsAlive);
        assertEquals(0, stats.passes + stats.lowResPasses + stats.uploads + stats.uploadBytes + stats.copies);
        // Targets stay alive across frames until the backend releases them.
        assertTrue(stats.targetsAlive);
        stats.targetsAlive = false;
        stats.beginFrame();
        assertSame(last, stats.lastFrame());
        assertEquals(0, last.passes);
        assertFalse(last.targetsAlive);
    }

    @Tag("alloc")
    @Test
    void beginFrameDoesNotAllocate() {
        RenderStats stats = new RenderStats();
        AllocationProbe.assertNoAllocation("stats", () -> {
            stats.passes++;
            stats.beginFrame();
        }, 20_000, 100_000);
    }
}
