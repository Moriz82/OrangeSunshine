package moriz.orangesunshine.test;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

class AllocationProbeTest {
    /** Keeps each allocation reachable, so the JIT cannot remove it. */
    private static Object sink;

    @Tag("alloc")
    @Test
    void steadyAllocationFailsEveryWindow() {
        assertThrows(AssertionFailedError.class, () -> AllocationProbe.assertNoAllocation("probe self-test",
                () -> sink = new int[1], 1_000, 1_000));
    }

    @Tag("alloc")
    @Test
    void allocationFreeBodyPasses() {
        int[] counter = new int[1];
        AllocationProbe.assertNoAllocation("probe self-test", () -> counter[0]++, 1_000, 1_000);
    }
}
