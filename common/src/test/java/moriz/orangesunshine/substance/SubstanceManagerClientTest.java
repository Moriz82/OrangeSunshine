package moriz.orangesunshine.substance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import moriz.orangesunshine.config.SubstanceConfig;

/** The client copy of the server's definitions and timing (Plan 3 Task 4, notes 7 and 8a). */
class SubstanceManagerClientTest {
    private static final List<Substance> ONE = List.of(TestSubstances.substance("lsd", "", ""));

    @AfterEach
    void forgetTheServer() {
        SubstanceManager.resetClient();
    }

    /** Note 8a: the client ticks its copy with the server's time scale and minimum active ticks. */
    @Test
    void clientKeepsTheServerTiming() {
        SubstanceManager.acceptFromServer(ONE, 2.5f, 600, true);
        assertEquals(1, SubstanceManager.client().size());
        SubstanceConfig timing = SubstanceManager.clientTiming();
        assertEquals(2.5f, timing.clampedTimeScale());
        assertEquals(600, timing.minActiveTicks);
    }

    /** Note 7: a disconnect forgets the server, so the next server starts from no definitions and the default timing. */
    @Test
    void resetClientForgetsTheServer() {
        SubstanceManager.acceptFromServer(ONE, 2.5f, 600, true);
        SubstanceManager.resetClient();
        assertSame(SubstanceIndex.EMPTY, SubstanceManager.client());
        assertEquals(1f, SubstanceManager.clientTiming().clampedTimeScale());
        assertEquals(SubstanceConfig.DEFAULT_MIN_ACTIVE_TICKS, SubstanceManager.clientTiming().minActiveTicks);
    }

    /** Owner decision P4-R6: the client keeps the server's breakthrough switch, and a disconnect restores the default (on). */
    @Test
    void clientKeepsBreakthroughSwitch() {
        SubstanceManager.acceptFromServer(List.of(), 1f, 1200, false);
        assertFalse(SubstanceManager.clientTiming().breakthroughs);
        SubstanceManager.resetClient();
        assertTrue(SubstanceManager.clientTiming().breakthroughs);
    }
}
