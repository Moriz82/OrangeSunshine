package moriz.orangesunshine.test;

import java.util.Iterator;
import java.util.List;

import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Runs steps one after another, each on as many server ticks as it needs, from one
 * {@link GameTestHelper#onEachTick} runnable. A GameTest server runs its ticks without waiting,
 * so a test can wait for machines and light. Register the steps in the test method, not in a
 * scheduled runnable: the test framework iterates its scheduled runnables while it runs them.
 */
final class TickSteps {
    private TickSteps() {
    }

    /** A step. {@link #tick} runs once per server tick, the first time in the tick the step starts, until it returns true. */
    interface Step {
        boolean tick();
    }

    /** Runs {@code steps} in order, then {@code whenDone} in the tick the last step finishes. */
    static void run(GameTestHelper helper, List<? extends Step> steps, Runnable whenDone) {
        Iterator<? extends Step> remaining = steps.iterator();
        Step[] current = new Step[1];
        boolean[] finished = new boolean[1];
        helper.onEachTick(() -> {
            while (!finished[0]) {
                if (current[0] == null) {
                    if (!remaining.hasNext()) {
                        finished[0] = true;
                        whenDone.run();
                        return;
                    }
                    current[0] = remaining.next();
                }
                if (!current[0].tick()) {
                    return;
                }
                current[0] = null;
            }
        });
    }
}
