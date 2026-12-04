package moriz.orangesunshine.fabric;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import moriz.orangesunshine.test.PSGameTests;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * The {@code fabric-gametest} entrypoint. Fabric API reads it only when the GameTest runner is
 * enabled ({@code -Dfabric-api.gametest}, see the {@code gametest} run) or in a development
 * environment. This class is test code (ruling P2): the release jar leaves it out
 * ({@code moriz.build.JarVerifier.TEST_CODE}), and its {@code fabric.mod.json} has no
 * {@code fabric-gametest} entrypoint ({@code releaseModJson} in {@code fabric/build.gradle}).
 *
 * <p>Fabric finds tests through {@code @GameTest} methods. Each method here is an empty stub
 * whose name is the camel-case name of a {@link PSGameTests#ALL} entry, and
 * {@link #invokeTestMethod} runs the shared test. The test id is
 * {@code orangesunshine:fabric_game_tests_<entry name>}.
 */
public final class FabricGameTests implements CustomTestMethodInvoker {
    public FabricGameTests() {
        Set<String> stubs = Arrays.stream(FabricGameTests.class.getMethods())
                .filter(method -> method.isAnnotationPresent(GameTest.class))
                .map(method -> entryName(method.getName()))
                .collect(Collectors.toCollection(TreeSet::new));
        Set<String> shared = PSGameTests.ALL.stream()
                .map(PSGameTests.Entry::name)
                .collect(Collectors.toCollection(TreeSet::new));
        if (!stubs.equals(shared)) {
            throw new IllegalStateException("FabricGameTests stubs " + stubs + " do not match PSGameTests.ALL " + shared);
        }
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) {
        PSGameTests.get(entryName(method.getName())).test().accept(helper);
    }

    private static String entryName(String methodName) {
        return methodName.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void smokeModLoaded(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugPayloadCodecRoundTrip(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugPropertiesSaveLoadRoundTrip(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void syncOnJoinSendsFullState(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugStateSurvivesRespawn(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void allRecipesLoad(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void allLootTablesLoad(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void allAdvancementsLoad(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void allStructureTemplatesLoad(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void craftingDirtGridMatchesNothing(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void customCraftingRecipesMatchOwnInputs(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void lsaBlotterMatchesDistilledFluid(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sleepDeprivationGameRuleRegistered(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void juniperSignsHaveBlockEntities(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugDealerPoiMatchesDryingTables(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugAddictKeepsProfessionWithoutJobSite(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugCommandRegistered(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void fuelRegistered(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void compostRegistered(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void flammableBlocksRegistered(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void strippableLogsRegistered(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void placedFeaturesExist(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void plainsHasSulfurOre(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dealerTradesPresent(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void placedModFluidsKeepTheirFluid(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void entityInModFluidBehavesLikeWater(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void joblessFarmerLosesProfession(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void creativeTabsBuildWithoutDuplicates(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dryingTableMenuBindsToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void barrelMenuBindsToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void distilleryMenuBindsToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void flaskMenuBindsToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void mashTubMenuBindsToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void mortarPestleMenuBindsToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void mixingTableMenuBindsToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void enchantedItemsInMachinesRoundTrip(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void paperBagKeepsEnchantedContents(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void oresAndPottedMorningGloryDropItems(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void unknownDrugInfluenceIsDroppedOnLoad(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void entityTrackingRangesMatchOriginal(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyItemHasModelTextureAndName(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyBlockPlaceBreakDrops(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyItemObtainable(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyRecipeCraftable(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyConsumableAppliesItsSubstance(GameTestHelper helper) {
    }
}
