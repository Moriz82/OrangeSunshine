package moriz.orangesunshine.fabric.clienttest;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;

import moriz.orangesunshine.client.clienttest.Image;
import moriz.orangesunshine.client.clienttest.ScenarioCommands;
import moriz.orangesunshine.client.clienttest.ScenarioHost;
import moriz.orangesunshine.test.PlaytestResults;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;

/**
 * {@link ScenarioHost} on Fabric's client GameTest context (Plan 4 Task 6). The test thread and the client run in
 * lock step (fabric-client-gametest-api-v1 4.3.5 {@code ThreadingImpl}): after each tick the client waits on its
 * semaphore until the test thread calls a wait, so the client advances only inside {@link #waitTicks},
 * {@link #onClient} tasks and the screenshot's own tick loop. No step here joins a client future.
 */
final class FabricScenarioHost implements ScenarioHost {
    static final int SHOT_WIDTH = 854;
    static final int SHOT_HEIGHT = 480;
    static final float SHOT_TICK_DELTA = 0.5f;

    private final ClientGameTestContext context;
    private final TestSingleplayerContext singleplayer;
    private final Path outputDir;

    FabricScenarioHost(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
        this.context = context;
        this.singleplayer = singleplayer;
        String dir = System.getProperty(PlaytestResults.DIR_PROPERTY);
        this.outputDir = dir == null || dir.isBlank() ? null : Path.of(dir);
    }

    @Override
    public void waitTicks(int ticks) {
        context.waitTicks(ticks);
    }

    @Override
    public <T> T onClient(Function<Minecraft, T> action) {
        return context.computeOnClient(action::apply);
    }

    @Override
    public Image screenshot(String name) {
        Path file = outputDir().resolve(name + ".png");
        Path saved = context.takeScreenshot(TestScreenshotOptions.of(file.getFileName().toString().replaceFirst("\\.png$", ""))
                .withTickDelta(SHOT_TICK_DELTA)
                .withSize(SHOT_WIDTH, SHOT_HEIGHT)
                .disableCounterPrefix()
                .withDestinationDir(file.getParent()));
        return Image.read(saved);
    }

    @Override
    public Image windowScreenshot(String name) {
        Path file = outputDir().resolve(name + ".png");
        Path saved = context.takeScreenshot(TestScreenshotOptions.of(file.getFileName().toString().replaceFirst("\\.png$", ""))
                .withTickDelta(SHOT_TICK_DELTA)
                .disableCounterPrefix()
                .withDestinationDir(file.getParent()));
        return Image.read(saved);
    }

    @Override
    public void resizeWindow(int width, int height) {
        context.getInput().resizeWindow(width, height);
    }

    @Override
    public void command(String command) {
        List<String> failures = singleplayer.getServer().computeOnServer(server ->
                ScenarioCommands.run(server, ClientPlaytests.onlyPlayer(server), command));
        ScenarioCommands.check(command, failures);
    }

    @Override
    public Path outputDir() {
        if (outputDir == null) {
            throw new IllegalStateException("system property " + PlaytestResults.DIR_PROPERTY
                    + " is not set: the client scenarios need the playtest folder (runClientGameTest sets it)");
        }
        return outputDir;
    }

    @Override
    public String loader() {
        return "fabric";
    }
}
