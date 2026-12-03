package moriz.orangesunshine.neoforge;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.test.PSGameTests;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Registers every {@link PSGameTests#ALL} entry as a test function and a test instance
 * ({@code orangesunshine:<entry name>}) for the {@code gameTestServer} run.
 *
 * <p>The test instances are registered in code through {@link RegisterGameTestsEvent} instead
 * of {@code test_instance} JSON: NeoForge fires that event only when GameTests are enabled,
 * so the release jar ships no test data, and a new {@code ALL} entry needs no extra file.
 * Nothing is registered in production ({@link GameTestHooks#isGametestEnabled()} is false).
 */
final class NeoForgeGameTests {
    /** Vanilla's empty structure (data/minecraft/structure/empty.nbt). */
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private NeoForgeGameTests() {
    }

    static void register(IEventBus modEventBus) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        modEventBus.addListener(NeoForgeGameTests::registerFunctions);
        modEventBus.addListener(NeoForgeGameTests::registerTests);
    }

    private static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (PSGameTests.Entry entry : PSGameTests.ALL) {
                helper.register(OrangeSunshine.id(entry.name()), entry.test());
            }
        });
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition> environment = event.registerEnvironment(OrangeSunshine.id("default"));
        for (PSGameTests.Entry entry : PSGameTests.ALL) {
            Identifier id = OrangeSunshine.id(entry.name());
            event.registerTest(id, new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id),
                    new TestData<>(environment, EMPTY_STRUCTURE, PSGameTests.MAX_TICKS, 0, true)));
        }
    }
}
