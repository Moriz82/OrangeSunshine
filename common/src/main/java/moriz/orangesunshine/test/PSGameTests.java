package moriz.orangesunshine.test;

import java.util.List;
import java.util.function.Consumer;
import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Server GameTests shared by both loaders. Each test is a static method that receives the
 * {@link GameTestHelper} and must call {@link GameTestHelper#succeed()} within
 * {@link #MAX_TICKS} ticks. Add every test to {@link #ALL}:
 * <ul>
 *   <li>NeoForge registers every entry as a test function and test instance
 *       ({@code moriz.orangesunshine.neoforge.NeoForgeGameTests}).</li>
 *   <li>Fabric needs a {@code @GameTest} stub with the camel-case name of the entry in
 *       {@code moriz.orangesunshine.fabric.FabricGameTests}. The Fabric run fails if a stub is
 *       missing.</li>
 * </ul>
 * Run them with {@code ./gradlew :fabric:runGametest :neoforge:runGameTestServer}.
 */
public final class PSGameTests {
    /** Fabric's {@code @GameTest} default. NeoForge uses the same limit. */
    public static final int MAX_TICKS = 20;

    /** A test: {@code name} is its snake-case id path (the test id is {@code orangesunshine:<name>} on NeoForge). */
    public record Entry(String name, Consumer<GameTestHelper> test) {
    }

    public static final List<Entry> ALL = List.of(
            new Entry("smoke_mod_loaded", PSGameTests::smokeModLoaded));

    private PSGameTests() {
    }

    /** Returns the entry named {@code name}. */
    public static Entry get(String name) {
        return ALL.stream()
                .filter(entry -> entry.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no GameTest named " + name));
    }

    static void smokeModLoaded(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(OrangeSunshine.id("joint")),
                "item orangesunshine:joint is registered");
        helper.succeed();
    }
}
