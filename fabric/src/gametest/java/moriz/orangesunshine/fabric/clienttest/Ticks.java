package moriz.orangesunshine.fabric.clienttest;

import java.util.function.BooleanSupplier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Waits that may read both the client and the server ({@link ClientGameTestContext#waitFor} reads only the client). */
final class Ticks {
    private Ticks() {
    }

    /**
     * Ticks until {@code condition} holds and returns the ticks waited. Throws an
     * {@link AssertionError} naming {@code what} after {@code timeout} ticks.
     */
    static int until(ClientGameTestContext context, int timeout, String what, BooleanSupplier condition) {
        for (int tick = 0; ; tick++) {
            if (condition.getAsBoolean()) {
                return tick;
            }
            if (tick >= timeout) {
                throw new AssertionError("timed out after " + timeout + " ticks waiting until " + what);
            }
            context.waitTick();
        }
    }
}
