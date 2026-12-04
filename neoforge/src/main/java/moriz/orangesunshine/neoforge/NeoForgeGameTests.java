package moriz.orangesunshine.neoforge;

import java.util.List;
import java.util.stream.Stream;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.test.PSGameTests;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Registers every {@link PSGameTests#ALL} entry as a test function and a test instance
 * ({@code orangesunshine:<entry name>}) for the {@code gameTestServer} run.
 *
 * <p>The test instances are registered in code through {@link RegisterGameTestsEvent} instead
 * of {@code test_instance} JSON: NeoForge fires that event only when GameTests are enabled,
 * so the release jar ships no test data, and a new {@code ALL} entry needs no extra file.
 *
 * <p>This class is test code (ruling P2): the release jar leaves it out
 * ({@code moriz.build.JarVerifier.TEST_CODE}). It is a second {@code @Mod} entrypoint of the
 * mod, so no shipped class names it, and FML finds entrypoints by scanning the mod jar, so a
 * release jar never loads it. In dev it registers its listeners only when
 * {@link GameTestHooks#isGametestEnabled()} is true. NeoForge itself fires
 * {@link RegisterGameTestsEvent} only then. It is true in every dev run, the
 * {@code gameTestServer} run included ({@code ServerModLoader.load(true)} marks the GameTest
 * server before the mods are built), and always false in production.
 *
 * <p>{@link #NEOFORGE_ONLY} adds tests of NeoForge types that common code cannot name. They are
 * registered the same way.
 */
@Mod(OrangeSunshine.MOD_ID)
public final class NeoForgeGameTests {
    /** Vanilla's empty structure (data/minecraft/structure/empty.nbt). */
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    /** Tests that only NeoForge runs. */
    private static final List<PSGameTests.Entry> NEOFORGE_ONLY = List.of(
            new PSGameTests.Entry("mod_fluids_have_own_fluid_types", NeoForgeGameTests::modFluidsHaveOwnFluidTypes));

    public NeoForgeGameTests(IEventBus modEventBus) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        modEventBus.addListener(NeoForgeGameTests::registerFunctions);
        modEventBus.addListener(NeoForgeGameTests::registerTests);
    }

    private static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            allEntries().forEach(entry -> helper.register(OrangeSunshine.id(entry.name()), entry.test()));
        });
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition> environment = event.registerEnvironment(OrangeSunshine.id("default"));
        allEntries().forEach(entry -> {
            Identifier id = OrangeSunshine.id(entry.name());
            event.registerTest(id, new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id),
                    new TestData<>(environment, EMPTY_STRUCTURE, PSGameTests.MAX_TICKS, 0, true)));
        });
    }

    private static Stream<PSGameTests.Entry> allEntries() {
        return Stream.concat(PSGameTests.ALL.stream(), NEOFORGE_ONLY.stream());
    }

    /**
     * Every mod fluid has its own fluid type in {@code neoforge:fluid_type}, registered under the
     * fluid's id. It is not {@code WATER_TYPE}: NeoForge renders a fluid from its type's client
     * extensions, so a shared type would draw every mod fluid like water. The source fluid, the
     * flowing fluid and the placed state share the type, and the type is water-like, so entities
     * count as in water.
     */
    static void modFluidsHaveOwnFluidTypes(GameTestHelper helper) {
        FluidType water = NeoForgeMod.WATER_TYPE.value();
        for (SimpleFluid fluid : SimpleFluid.all()) {
            FluidType type = fluid.getPhysical().getStandingFluid().getFluidType();
            helper.assertTrue(type != water, fluid.getId() + " has its own fluid type, not water's");
            helper.assertValueEqual(fluid.getId(), NeoForgeRegistries.FLUID_TYPES.getKey(type),
                    "fluid type id of " + fluid.getId());
            helper.assertTrue(fluid.getPhysical().getFlowingFluid().getFluidType() == type,
                    "flowing " + fluid.getId() + " shares the fluid type");
            helper.assertTrue(fluid.getPhysical().getDefaultState().getFluidType() == type,
                    "the fluid state of " + fluid.getId() + " reports the fluid type");
            helper.assertTrue(type.getIsWaterLike(), "the fluid type of " + fluid.getId() + " is water-like");
        }
        helper.succeed();
    }
}
