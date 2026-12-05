package moriz.orangesunshine.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.management.ManagementFactory;

/** Fails a test when a loop allocates on the current thread. Run with {@code -XX:-DoEscapeAnalysis}. */
public final class AllocationProbe {
    /**
     * Measured windows before the probe fails. A one-time event on the test thread (a late C2 compile,
     * a deoptimization) can fall into one window when the machine is busy. A body that allocates in its
     * steady state allocates in every window, so it still fails.
     */
    static final int WINDOWS = 3;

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
        // A C2 compile request for this method resolves the string constants of this class on the calling thread.
        // When the request comes inside the window, it counts 80 bytes (the message recipe). Resolve it here.
        message(label, 0L, iterations);
        long bytes = 0;
        for (int window = 0; window < WINDOWS; window++) {
            long before = bean.getCurrentThreadAllocatedBytes();
            for (int i = 0; i < iterations; i++) {
                body.run();
            }
            bytes = bean.getCurrentThreadAllocatedBytes() - before;
            if (bytes == 0) {
                return;
            }
        }
        assertEquals(0L, bytes, message(label, bytes, iterations));
    }

    private static String message(String label, long bytes, int iterations) {
        return label + " allocated " + bytes + " bytes in " + iterations + " iterations";
    }
}
