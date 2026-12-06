package moriz.orangesunshine.fabric;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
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
 * whose name is the camel-case name of a {@link PSGameTests#ALL} entry and whose
 * {@code maxTicks} is the entry's limit, and
 * {@link #invokeTestMethod} runs the shared test. The test id is
 * {@code orangesunshine:fabric_game_tests_<entry name>}.
 */
public final class FabricGameTests implements CustomTestMethodInvoker {
    public FabricGameTests() {
        Map<String, Integer> stubs = Arrays.stream(FabricGameTests.class.getMethods())
                .filter(method -> method.isAnnotationPresent(GameTest.class))
                .collect(Collectors.toMap(method -> entryName(method.getName()),
                        method -> method.getAnnotation(GameTest.class).maxTicks(), (a, b) -> a, TreeMap::new));
        Map<String, Integer> shared = PSGameTests.ALL.stream()
                .collect(Collectors.toMap(PSGameTests.Entry::name, PSGameTests.Entry::maxTicks, (a, b) -> a, TreeMap::new));
        if (!stubs.equals(shared)) {
            throw new IllegalStateException("FabricGameTests stubs (name=maxTicks) " + stubs + " do not match PSGameTests.ALL " + shared);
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
    public void drugDealerPoiIsMixingTable(GameTestHelper helper) {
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
    public void aliasesResolve(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void legacyItemStackLoadsAsCanonical(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void legacyBlockStateLoadsAsCanonical(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void removedItemsAliasToHarmlessItems(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void legacyCoccaineDrugStateLoadsAsCocaine(GameTestHelper helper) {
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

    @GameTest(maxTicks = PSGameTests.MACHINE_MAX_TICKS)
    public void everyMachineProcessesOneRecipe(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MACHINE_MAX_TICKS)
    public void machineHopperRoundTripConservesItems(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MACHINE_MAX_TICKS)
    public void machineSaveLoadMidProcess(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void fridgeProcessesBarkSolution(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void extractorProcessesWeedExtract(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void compressorProcessesLsdBottle(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void machineRejectsExtraItems(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void idleMachineDoesNoWork(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void brokenMachineDropsContents(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void parkedMachineRecipesRestored(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void processingMachineMenusBindToBlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.PROCESSING_MACHINE_MAX_TICKS)
    public void machineWithoutBlockEntityRecovers(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void machineRestartsOnRecipeChange(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void bunsenBurnerProcessesOneRecipe(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void trayProcessesOneRecipe(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void hopperFedMachinesNeverJam(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MASH_TUB_MAX_TICKS)
    public void mashTubHopperKeepsExtraIngredient(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void mashingRecipeMatchesPartialSupplyInAnyOrder(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.DRYING_MAX_TICKS)
    public void dryingTableTakesConfigTime(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.DRYING_MAX_TICKS)
    public void dryingTablePausesUnderRoof(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void barrelPlacedLookingDownFacesSideways(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void verticalBarrelTurnsSidewaysOnUse(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void fluidOnlyRecipeLoadsAndMatches(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void fillDoesNotReplaceOtherFluid(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void cocaineFillRecipeReachable(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void mixingNeedsAllIngredients(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void cocaineCupPoursIntoSyringe(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.CROP_MAX_TICKS)
    public void everyCropGrowsAndDrops(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.CROP_MAX_TICKS)
    public void bonemealAdvancesEveryCrop(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugSetAddLockUnlock(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugCommandsRejectBadInput(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void hallucinateAndVomit(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugDoseCommandAppliesTier(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugCommandAcceptsAlias(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugToleranceCommandSetsValue(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugClearKeepsTolerance(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugSuggestsSubstanceIds(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void substancesLoaded(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void blotterLooksUpLsdCommon(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void bongLooksUpOffHand(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void malformedSubstanceFileIsSkipped(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void definitionsPayloadRoundTrip(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void definitionsSentOnJoin(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sourinAirAlsoDosesCaffeine(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.BREAKTHROUGH_MAX_TICKS)
    public void serverEvaluatorHonoursSwitch(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void peyoteJointAlsoDosesNicotine(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void doseSyncsOnlyOnChange(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void rapidRedoseSendsOnlyTierChanges(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void respawnClearsDosesKeepsTolerance(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void legacyDrugStateMigrates(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void legacyDrugsOfOneSubstanceAllStop(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void unknownSubstanceInSavedStateIsKept(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void applyDoseAlsoDosesSecondary(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void doseSyncsUnitsWithinTier(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyFeatureSpecDoseItemDoses(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void threeBongRipsAreCommon(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void bottleIsHeavy(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void ayahuascaIsDrinkable(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void potencyTooltipHasNoNumbers(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void emptyBongShowsHint(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void bongFillsFromWaterAndEmptiesAfterConfiguredUses(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void emptyBongCannotBeSmoked(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void unfermentedDrinkGivesNoAlcohol(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void bridgeDrivesLegacyChannel(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void serverSourceReportsDosedPlayer(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sourcesReplaceLegacyDefaults(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void gameOnlyStatesWriteThroughLegacyMapping(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void payloadKeepsBridgedChannel(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void bridgeZeroesReleasedChannel(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void crossToleranceReducesMushrooms(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dangerousPairDealsRespiratoryDamage(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void opioidOverdoseLine(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void classicPsychedelicsNeverDealOverdoseDamage(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugWearOffShowsCraving(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void seizureTriggersAtHeavyFlakka(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void naloxoneClearsOpioids(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void furosemideFlushesStomach(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void unsafePairVomitsNeverKill(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.CONSEQUENCE_MAX_TICKS)
    public void dangerousPairHurtsOnServerTicks(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void stimulantClearsSleepDeprivationOnServer(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void afterEffectsCarryNoRisk(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void lacedPerc30RevealsOnlyAfterUse(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void shroomsTagResolvesBothItems(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void peyoteSeedsPlacePeyotePlant(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void kavaPlantDropsRoot(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void matureWheatCanDropErgot(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyItemHasUse(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void shearsCutPoppyAndBottleCollectsOpium(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void shearsTakeSanPedroCutting(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sanPedroGrowsOnItself(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void restoredPlantLoot(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void juniperBoatPlacesOnWater(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void juniperChestBoatKeepsItsChest(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everySyntheticChainCompletes(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void glassmeltAndAngelWashDiffer(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void pressedFentanylPillIsLaced(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void closingRiftDropsSalt(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void nbomeBlotterTooltipIsBitter(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void tearingTabLowersCount(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sheetModelStageMatchesCount(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void lastTabRemovesSheet(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void tabGivesCommonPotency(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sheetCannotBeEaten(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void fullInventoryDropsTab(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void craftedSheetIsFull(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sanPedroLootHasNoDuplicatePools(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void juniperTreeBiomeTagNotEmpty(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void tilledPatchPlacesCrops(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void untilledPatchesPlacePlants(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void jungleHasKavaPatch(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void overworldHasPsychOre(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void templeChestContainsModPool(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void modChestTablesAreInjected(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void grassDropsRyeSeed(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void injectLootRejectsDuplicate(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void villageTemplatesNameRegisteredBlocks(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void vanillaVillagePoolsHaveModHouses(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void doseGrantsDrugEffectsAdvancement(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void wineGrantsDrinkWine(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void mashDepositGrantsWashAdvancement(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void feedingVillagerGrantsAdvancement(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void hangoverGrantsAdvancement(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drinkIconsGrantTheirAdvancement(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dryingAdvancementsNeedDriedItems(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void shmokestackzPoiIsDryingTable(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drFleurPoiIsCompoundExtractor(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void shmokeStackzProfessionAliasResolves(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void shmokestackzAndDrFleurTradesMatchFeatureSpec(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drFleurSellsPrescriptions(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dealerSellsCounterfeitPerc30(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dealerSellsKavaBowl(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everyModProfessionHasVillagerAndZombieTextures(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void shmokestackzWorksTheDryingTable(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dryingTableWorkBelongsToShmokestackz(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.RESTOCK_MAX_TICKS)
    public void dealerRestocksAtMixingTable(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void staleModPoiRecordsRepairOnSectionLoad(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void correctModPoiRecordIsKeptOnSectionLoad(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void howToBookHasTitleAndPages(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dealerSellsHowToBooks(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void howToBookLootTablesGiveTheBook(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void howToBooksAreInTheirChests(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void paperBagModelDataFollowsContents(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void fluidContainersHoldCustomDataOnlyWhenFilled(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void featureSpecRecipeIdsLoaded(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void everySubstanceSourceItemIsRegistered(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void drugCommandNeedsGamemasterPermission(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void juniperBoatsHaveVanillaBoatTags(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void dispenserPlacesJuniperBoats(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void distilledWheatMakesSunshineSpirit(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void sunshineSpiritYieldPerBucket(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void lsaBlotterYieldPerContainer(GameTestHelper helper) {
    }

    @GameTest(maxTicks = PSGameTests.MAX_TICKS)
    public void filledSpritesKeyOnFluidContents(GameTestHelper helper) {
    }
}
