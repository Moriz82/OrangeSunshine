package moriz.orangesunshine.client.clienttest;

import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import moriz.orangesunshine.client.effect.ClientEffects;
import net.minecraft.client.Minecraft;

/**
 * A running dev client that the effect screenshot scenarios drive from their own test thread (Plan 4 Task 6). On
 * Fabric it is the client GameTest context (the client advances only inside its wait calls, so a scenario never
 * joins a client future: every future an {@link #onClient} step returns is followed by {@link #waitUntil}). On
 * NeoForge it is the client playtest driver's thread.
 */
public interface ScenarioHost {
    /** Waits for {@code ticks} client ticks. */
    void waitTicks(int ticks);

    /** Waits until at least {@code frames} more frames have been rendered. Ticks in between. */
    default void waitFrames(int frames) {
        long target = onClient(client -> ClientEffects.frame().frameIndex()) + frames;
        waitUntil(() -> onClient(client -> ClientEffects.frame().frameIndex()) >= target, frames + 200);
    }

    /**
     * Ticks until {@code condition} holds. Fails the scenario ({@link AssertionError}) after {@code maxTicks} ticks.
     * {@code condition} runs on the test thread: it reads the client through {@link #onClient}.
     */
    default void waitUntil(BooleanSupplier condition, int maxTicks) {
        for (int tick = 0; !condition.getAsBoolean(); tick++) {
            if (tick >= maxTicks) {
                throw new AssertionError("timed out after " + maxTicks + " ticks waiting for a scenario condition");
            }
            waitTicks(1);
        }
    }

    /** Runs {@code action} on the client thread and returns its result. */
    <T> T onClient(Function<Minecraft, T> action);

    /**
     * Renders one frame at 854 x 480 with partial tick 0.5, saves it as {@code outputDir()/<name>.png} ({@code name}
     * may hold folders) and returns its pixels.
     */
    Image screenshot(String name);

    /**
     * Renders one frame at the current window size with partial tick 0.5, saves it as {@code outputDir()/<name>.png}
     * and returns its pixels. For the resize scenarios, where {@link #screenshot} would reset the size.
     */
    Image windowScreenshot(String name);

    void resizeWindow(int width, int height);

    /**
     * Runs {@code command} (without a slash) as the player on the integrated server and returns when it has run.
     * Fails the scenario ({@link AssertionError}) when the command fails, except the "nothing changed" failures of
     * {@link ScenarioCommands#NO_OP_FAILURES}.
     */
    void command(String command);

    /** The playtest folder ({@code build/playtest} of the loader project). */
    Path outputDir();

    /** {@code fabric} or {@code neoforge}, for output folders and suite names. */
    String loader();
}
