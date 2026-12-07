package moriz.orangesunshine.fabric.clienttest;

import moriz.orangesunshine.client.clienttest.EffectScreenshotScenarios;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The effect screenshot harness on Fabric (Plan 4 Task 6): the shared {@link EffectScreenshotScenarios} in a flat
 * creative world through {@link FabricScenarioHost}. The suite {@code effects-fabric} writes its results like the
 * other playtests, and {@code PlaytestVerdict} fails the run when it has an unexpected failure.
 */
public class EffectScreenshotGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = ClientPlaytests.createWorld(context)) {
            ClientPlaytests.prepareWorld(context, singleplayer);
            EffectScreenshotScenarios.run(new FabricScenarioHost(context, singleplayer));
        } finally {
            ClientPlaytests.setHideGui(context, false);
        }
    }
}
