package moriz.orangesunshine.fabric.clienttest;

import java.nio.file.Path;

import moriz.orangesunshine.test.ScreenshotChecks;
import moriz.orangesunshine.test.ScreenshotChecks.Shot;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Screenshots as evidence, checked with the shared {@link ScreenshotChecks}. */
final class Screenshots {
    private Screenshots() {
    }

    /** Takes a screenshot {@code <dir>/<name>.png} and returns its measurements. */
    static Shot take(ClientGameTestContext context, Path dir, String name) {
        return ScreenshotChecks.measure(context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir)));
    }
}
