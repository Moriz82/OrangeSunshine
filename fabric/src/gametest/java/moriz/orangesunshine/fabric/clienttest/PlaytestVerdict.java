package moriz.orangesunshine.fabric.clienttest;

import java.util.List;

import moriz.orangesunshine.test.PlaytestResults;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The last client GameTest (fabric.mod.json lists it last). The playtests record their failures
 * and go on, so every suite runs and writes its results. This test then fails the run when a
 * suite had an unexpected failure.
 */
public class PlaytestVerdict implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        List<String> failed = PlaytestResults.failedSuites();
        if (!failed.isEmpty()) {
            throw new AssertionError("playtest suites with failures: " + String.join("; ", failed));
        }
    }
}
