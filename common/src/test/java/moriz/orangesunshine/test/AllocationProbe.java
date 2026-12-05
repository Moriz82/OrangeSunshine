package moriz.orangesunshine.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.management.ManagementFactory;

/** Fails a test when a loop allocates on the current thread. Run with {@code -XX:-DoEscapeAnalysis}. */
public final class AllocationProbe {
    private AllocationProbe() {
    }

    public static void assertNoAllocation(String label, Runnable body, int warmup, int iterations) {
        com.sun.management.ThreadMXBean bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        for (int i = 0; i < warmup; i++) {
            body.run();
        }
        // The counter calls allocate on first use. Call twice so the measured window has none.
        bean.getCurrentThreadAllocatedBytes();
        bean.getCurrentThreadAllocatedBytes();
        long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < iterations; i++) {
            body.run();
        }
        long after = bean.getCurrentThreadAllocatedBytes();
        assertEquals(0L, after - before, label + " allocated " + (after - before) + " bytes in " + iterations + " iterations");
    }
}
