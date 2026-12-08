package moriz.orangesunshine.fabric.clienttest;

import moriz.orangesunshine.client.clienttest.RenderBackendScenarios;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The R2 backend scenarios on Fabric (Plan 4 Task 7): the shared {@link RenderBackendScenarios} in a flat creative
 * world through {@link FabricScenarioHost}. The suite {@code render-fabric} writes its results like the other
 * playtests, and {@code PlaytestVerdict} fails the run when it has an unexpected failure.
 */
public class RenderBackendGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = ClientPlaytests.createWorld(context)) {
            ClientPlaytests.prepareWorld(context, singleplayer);
            RenderBackendScenarios.run(new FabricScenarioHost(context, singleplayer));
        } finally {
            ClientPlaytests.setHideGui(context, false);
        }
    }
}
