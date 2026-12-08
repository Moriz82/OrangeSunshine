package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import moriz.orangesunshine.client.effect.EffectOverrides;
import moriz.orangesunshine.effect.BreakthroughStyle;
import net.minecraft.client.Minecraft;

/** Plan 4 Task 6 fix round 1: a forced breakthrough keeps the settle contract of the shots (ruling P4-R9 C12). */
class ScenarioSupportTest {

    @AfterEach
    void clearOverrides() {
        EffectOverrides.clear();
    }

    @Test
    void baselineAfterAReleasedBreakthroughSettles() {
        FakeHost host = new FakeHost();
        ScenarioSupport support = new ScenarioSupport(host, "shots");
        support.baseline();
        assertEquals(1, host.settles, "the first baseline settles");

        support.breakthrough(BreakthroughStyle.DMT.ordinal(), 3, 0.5f);
        assertEquals(2, host.settles, "forcing the breakthrough settles");
        support.shot("immersed");
        assertEquals(2, host.settles, "a shot right after the forced phase does not settle twice");

        support.releaseBreakthrough();
        support.baseline();
        assertEquals(3, host.settles, "the baseline after the release settles");
    }

    @Test
    void baselineAfterAnUnreleasedBreakthroughSettles() {
        FakeHost host = new FakeHost();
        ScenarioSupport support = new ScenarioSupport(host, "shots");
        support.baseline();
        support.breakthrough(BreakthroughStyle.KETAMINE.ordinal(), 2, 0.5f);
        support.baseline();
        assertEquals(3, host.settles, "clearing the overrides releases the breakthrough and settles");
    }

    @Test
    void releaseWithoutABreakthroughKeepsTheSettledState() {
        FakeHost host = new FakeHost();
        ScenarioSupport support = new ScenarioSupport(host, "shots");
        support.baseline();
        support.releaseBreakthrough();
        support.baseline();
        assertEquals(1, host.settles, "nothing was forced, so nothing changes");
    }

    /**
     * Counts {@link ScenarioSupport#settle} waits ({@link #waitUntil} calls). Client steps run on the test thread
     * with no {@link Minecraft}: steps that read only static state work, and a step that reads the client (the
     * open screen) gets {@code null}.
     */
    private static final class FakeHost implements ScenarioHost {
        int settles;

        @Override
        public void waitTicks(int ticks) {
        }

        @Override
        public void waitUntil(BooleanSupplier condition, int maxTicks) {
            settles++;
        }

        @Override
        public <T> T onClient(Function<Minecraft, T> action) {
            try {
                return action.apply(null);
            } catch (NullPointerException e) {
                return null;
            }
        }

        @Override
        public Image screenshot(String name) {
            return ImageMetricsTest.flat(4, 4, 0xFF808080);
        }

        @Override
        public Image windowScreenshot(String name) {
            return screenshot(name);
        }

        @Override
        public void resizeWindow(int width, int height) {
        }

        @Override
        public void command(String command) {
        }

        @Override
        public Path outputDir() {
            return Path.of("unused");
        }

        @Override
        public String loader() {
            return "fake";
        }
    }
}
