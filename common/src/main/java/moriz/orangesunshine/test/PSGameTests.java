package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameRules;
import moriz.orangesunshine.PSGameplay;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.PSWoodTypes;
import moriz.orangesunshine.block.entity.BarrelBlockEntity;
import moriz.orangesunshine.block.entity.DistilleryBlockEntity;
import moriz.orangesunshine.block.entity.DryingTableBlockEntity;
import moriz.orangesunshine.block.entity.FlaskBlockEntity;
import moriz.orangesunshine.block.entity.MashTubBlockEntity;
import moriz.orangesunshine.block.entity.MixingTableBlockEntity;
import moriz.orangesunshine.block.entity.MortarPestleBlockEntity;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.fluid.ChemicalExtractFluid;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.item.PSItemGroups;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.item.PaperBagItem;
import moriz.orangesunshine.mixin.FireBlockInvoker;
import moriz.orangesunshine.network.MsgDrugProperties;
import moriz.orangesunshine.network.MsgHallucinate;
import moriz.orangesunshine.platform.NetworkHelper;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.recipe.ChangeRecepticalRecipe;
import moriz.orangesunshine.recipe.FillRecepticalRecipe;
import moriz.orangesunshine.recipe.FluidAwareShapelessRecipe;
import moriz.orangesunshine.recipe.FluidIngredient;
import moriz.orangesunshine.recipe.OptionalFluidIngredient;
import moriz.orangesunshine.recipe.RecipeUtils;
import moriz.orangesunshine.registry.PSAliases;
import moriz.orangesunshine.screen.DryingTableScreenHandler;
import moriz.orangesunshine.screen.FluidContraptionScreenHandler;
import moriz.orangesunshine.screen.MixingTableScreenHandler;
import moriz.orangesunshine.screen.MortarPestleScreenHandler;
import moriz.orangesunshine.screen.PSScreenHandlers;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.world.gen.ModPlacedFeatures;
import moriz.orangesunshine.world.gen.PSWorldGen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;

/**
 * Server GameTests shared by both loaders. Each test is a static method that receives the
 * {@link GameTestHelper} and must call {@link GameTestHelper#succeed()} within its
 * {@link Entry#maxTicks()} ticks ({@link #MAX_TICKS} unless the entry gives more). Add every
 * test to {@link #ALL}:
 * <ul>
 *   <li>NeoForge registers every entry as a test function and test instance
 *       ({@code moriz.orangesunshine.neoforge.NeoForgeGameTests}).</li>
 *   <li>Fabric needs a {@code @GameTest} stub with the camel-case name and the
 *       {@code maxTicks} of the entry in {@code moriz.orangesunshine.fabric.FabricGameTests}.
 *       The Fabric run fails if a stub is missing or has another limit.</li>
 * </ul>
 * Run them with {@code ./gradlew :fabric:runGametest :neoforge:runGameTestServer}.
 */
public final class PSGameTests {
    /** Fabric's {@code @GameTest} default. NeoForge uses the same limit. */
    public static final int MAX_TICKS = 20;
    /**
     * The limit of each {@link MachineTests} test. It runs every machine case one after another,
     * each for up to twice its recipe time, and a GameTest server runs ticks without waiting.
     */
    public static final int MACHINE_MAX_TICKS = 20_000;
    /**
     * The limit of the {@link ProcessingMachineTests} test that runs on real server ticks: one
     * recipe of 1000 ticks with a margin.
     */
    public static final int PROCESSING_MACHINE_MAX_TICKS = 1_200;
    /**
     * The limit of each {@link DryingTableTests} test: the roof test has four light waits of up to
     * {@link DryingTableTests#LIGHT_WAIT_TICKS}, three checks of 100 ticks and a drying time of 1000 ticks.
     */
    public static final int DRYING_MAX_TICKS = 6_000;
    /** The limit of the {@link MashTubTests} test: eight hopper moves, a stew of up to 6 steps of 30 ticks, and a settle time. */
    public static final int MASH_TUB_MAX_TICKS = 600;
    /** The limit of each {@link CropTests} test: the wait for daylight, then one tick per crop. */
    public static final int CROP_MAX_TICKS = 400;
    /** The limit of the {@link ConsequenceTests} test that runs on real server ticks: one dangerous damage interval with a margin. */
    public static final int CONSEQUENCE_MAX_TICKS = 300;
    /**
     * The limit of {@link SubstanceTests#serverEvaluatorHonoursSwitch}: a heavy smoked dmt dose reaches its
     * peak after its onset and come-up, 273 ticks at time scale 1 (2.5 of 11 active wiki minutes, scaled
     * up to the 1200 minimum active ticks), with a margin.
     */
    public static final int BREAKTHROUGH_MAX_TICKS = 600;
    /** The dealer restock test retries until vanilla WorkAtPoi may start (at most every 300 game ticks). */
    public static final int RESTOCK_MAX_TICKS = 400;

    /** The LSD dose (desired value) the drug state tests apply. */
    private static final double LSD_DOSE = 0.75;
    /** The LSD level (active value) the save and load test applies. */
    private static final double LSD_ACTIVE = 0.5;
    /** The lsd substance tolerance the respawn test sets before the death. */
    private static final float DEATH_TOLERANCE = 0.4f;
    /** Brain ticks the addict test waits. Vanilla ResetProfession runs on every brain tick. */
    private static final int ADDICT_CHECK_DELAY_TICKS = 10;

    /**
     * Recipe files in {@code data/orangesunshine/recipe}: 147 after the 1.21.11 data migration
     * ({@code dev-tools/migrate_data_1_21_11.py} prints it), 26 fridge, compound extractor and
     * compound compressor recipes of Plan 3 Task 8, the bunsen burner and tray recipe of Plan 3
     * Task 9, and 14 of Plan 3 Task 10 (weed_seeds, rye_seed, compound_extractor/psilocybin, the two
     * shroom drying recipes, peyote_seeds, bottle, the five judgment call 12 recipes,
     * juniper_hanging_sign and stripped_juniper_wood), and 21 of Plan 3 Task 11 (the feature spec
     * 9.2 synthetic chain, shared material and pill press rows), and 4 of Plan 3 Task 12 (the
     * feature spec 9.2 blotter sheet rows). Every one of them must load.
     */
    static final int EXPECTED_RECIPE_COUNT = 214;

    /** Substance files in {@code data/orangesunshine/substance} (feature spec 4.1, Plan 3 exit criteria). */
    static final int EXPECTED_SUBSTANCE_FILES = 36;

    /**
     * Mod blocks with a loot table key but no loot table file, mapped to the reason. Every other
     * mod block that does not use {@code noLootTable()} must have a loaded loot table, with or
     * without an item form. The list is exact: the test fails if an entry gets a loot table.
     */
    static final Map<String, String> BLOCKS_WITHOUT_LOOT_TABLE = Map.of(
            "mash_tub_edge", "edge part of the 3x3 mash tub: breaking it breaks the centre block, whose loot table drops the mash tub",
            "placed_drink", "drops the drinks it holds from its block entity when it is removed (PlacedDrinksBlock.Data.dropAllDrinks)");

    /**
     * Crafting recipes of the mod's own serializers that no grid can be built for from their
     * declared ingredients, with the reason. The list is exact: the test fails if an entry gets a
     * grid or another recipe has none.
     */
    static final Map<String, String> CRAFTING_RECIPES_WITHOUT_OWN_GRID = Map.of(
            "fluids/pour_drink", "declares no ingredients: it pours between any two fluid containers");

    /**
     * Crafting recipes whose own grid an earlier recipe also matches, mapped to that recipe, so
     * the recipe manager returns the other one. It is empty: {@code fluids/holder_with_cocaine}
     * no longer takes the syringe that {@code cocaine_syringe} takes (feature spec 15.1). The
     * list is exact, like {@link #CRAFTING_RECIPES_WITHOUT_OWN_GRID}.
     */
    static final Map<String, String> SHADOWED_CRAFTING_RECIPES = Map.of();

    /**
     * Mod fluids that {@code data/minecraft/tags/fluid/water.json} (from the original data pack)
     * does not list. On Fabric vanilla treats only tagged fluids as water, so entities ignore these
     * three. NeoForge gives every mod fluid a water-like fluid type, so entities swim in them. A
     * later plan decides whether the tag gets them. The list is exact, like
     * {@link #BLOCKS_WITHOUT_LOOT_TABLE}.
     */
    static final Set<String> FLUIDS_OUTSIDE_WATER_TAG = Set.of("agave", "kava", "bath_salts");

    /**
     * A test: {@code name} is its snake-case id path (the test id is {@code orangesunshine:<name>}
     * on NeoForge), and {@code maxTicks} is its time limit on both loaders.
     */
    public record Entry(String name, Consumer<GameTestHelper> test, int maxTicks) {
        /** A test with the default limit, {@link #MAX_TICKS}. */
        public Entry(String name, Consumer<GameTestHelper> test) {
            this(name, test, MAX_TICKS);
        }
    }

    public static final List<Entry> ALL = List.of(
            new Entry("smoke_mod_loaded", PSGameTests::smokeModLoaded),
            new Entry("drug_payload_codec_round_trip", PSGameTests::drugPayloadCodecRoundTrip),
            new Entry("drug_properties_save_load_round_trip", PSGameTests::drugPropertiesSaveLoadRoundTrip),
            new Entry("sync_on_join_sends_full_state", PSGameTests::syncOnJoinSendsFullState),
            new Entry("drug_state_survives_respawn", PSGameTests::drugStateSurvivesRespawn),
            new Entry("all_recipes_load", PSGameTests::allRecipesLoad),
            new Entry("feature_spec_recipe_ids_loaded", PSGameTests::featureSpecRecipeIdsLoaded),
            new Entry("every_substance_source_item_is_registered", PSGameTests::everySubstanceSourceItemIsRegistered),
            new Entry("all_loot_tables_load", PSGameTests::allLootTablesLoad),
            new Entry("all_advancements_load", PSGameTests::allAdvancementsLoad),
            new Entry("all_structure_templates_load", PSGameTests::allStructureTemplatesLoad),
            new Entry("crafting_dirt_grid_matches_nothing", PSGameTests::craftingDirtGridMatchesNothing),
            new Entry("custom_crafting_recipes_match_own_inputs", PSGameTests::customCraftingRecipesMatchOwnInputs),
            new Entry("lsa_blotter_matches_distilled_fluid", PSGameTests::lsaBlotterMatchesDistilledFluid),
            new Entry("sleep_deprivation_game_rule_registered", PSGameTests::sleepDeprivationGameRuleRegistered),
            new Entry("juniper_signs_have_block_entities", PSGameTests::juniperSignsHaveBlockEntities),
            new Entry("drug_dealer_poi_is_mixing_table", PSGameTests::drugDealerPoiIsMixingTable),
            new Entry("drug_addict_keeps_profession_without_job_site", PSGameTests::drugAddictKeepsProfessionWithoutJobSite),
            new Entry("drug_command_registered", PSGameTests::drugCommandRegistered),
            new Entry("fuel_registered", PSGameTests::fuelRegistered),
            new Entry("compost_registered", PSGameTests::compostRegistered),
            new Entry("flammable_blocks_registered", PSGameTests::flammableBlocksRegistered),
            new Entry("strippable_logs_registered", PSGameTests::strippableLogsRegistered),
            new Entry("placed_features_exist", PSGameTests::placedFeaturesExist),
            new Entry("plains_has_sulfur_ore", PSGameTests::plainsHasSulfurOre),
            new Entry("dealer_trades_present", PSGameTests::dealerTradesPresent),
            new Entry("placed_mod_fluids_keep_their_fluid", PSGameTests::placedModFluidsKeepTheirFluid),
            new Entry("entity_in_mod_fluid_behaves_like_water", PSGameTests::entityInModFluidBehavesLikeWater),
            new Entry("jobless_farmer_loses_profession", PSGameTests::joblessFarmerLosesProfession),
            new Entry("creative_tabs_build_without_duplicates", PSGameTests::creativeTabsBuildWithoutDuplicates),
            new Entry("drying_table_menu_binds_to_block", PSGameTests::dryingTableMenuBindsToBlock),
            new Entry("barrel_menu_binds_to_block", PSGameTests::barrelMenuBindsToBlock),
            new Entry("distillery_menu_binds_to_block", PSGameTests::distilleryMenuBindsToBlock),
            new Entry("flask_menu_binds_to_block", PSGameTests::flaskMenuBindsToBlock),
            new Entry("mash_tub_menu_binds_to_block", PSGameTests::mashTubMenuBindsToBlock),
            new Entry("mortar_pestle_menu_binds_to_block", PSGameTests::mortarPestleMenuBindsToBlock),
            new Entry("mixing_table_menu_binds_to_block", PSGameTests::mixingTableMenuBindsToBlock),
            new Entry("enchanted_items_in_machines_round_trip", PSGameTests::enchantedItemsInMachinesRoundTrip),
            new Entry("paper_bag_keeps_enchanted_contents", PSGameTests::paperBagKeepsEnchantedContents),
            new Entry("ores_and_potted_morning_glory_drop_items", PSGameTests::oresAndPottedMorningGloryDropItems),
            new Entry("unknown_drug_influence_is_dropped_on_load", PSGameTests::unknownDrugInfluenceIsDroppedOnLoad),
            new Entry("entity_tracking_ranges_match_original", PSGameTests::entityTrackingRangesMatchOriginal),
            new Entry("aliases_resolve", PSGameTests::aliasesResolve),
            new Entry("legacy_item_stack_loads_as_canonical", PSGameTests::legacyItemStackLoadsAsCanonical),
            new Entry("legacy_block_state_loads_as_canonical", PSGameTests::legacyBlockStateLoadsAsCanonical),
            new Entry("removed_items_alias_to_harmless_items", PSGameTests::removedItemsAliasToHarmlessItems),
            new Entry("legacy_coccaine_drug_state_loads_as_cocaine", PSGameTests::legacyCoccaineDrugStateLoadsAsCocaine),
            new Entry(RegistryCoverageTests.ITEM_ASSETS, RegistryCoverageTests::everyItemHasModelTextureAndName),
            new Entry(RegistryCoverageTests.BLOCK_DROPS, RegistryCoverageTests::everyBlockPlaceBreakDrops),
            new Entry(RegistryCoverageTests.OBTAINABLE, RegistryCoverageTests::everyItemObtainable),
            new Entry(RegistryCoverageTests.RECIPES, RegistryCoverageTests::everyRecipeCraftable),
            new Entry(RegistryCoverageTests.CONSUMABLES, RegistryCoverageTests::everyConsumableAppliesItsSubstance),
            new Entry(MachineTests.PROCESS, MachineTests::everyMachineProcessesOneRecipe, MACHINE_MAX_TICKS),
            new Entry(MachineTests.HOPPER, MachineTests::machineHopperRoundTripConservesItems, MACHINE_MAX_TICKS),
            new Entry(MachineTests.SAVE_LOAD, MachineTests::machineSaveLoadMidProcess, MACHINE_MAX_TICKS),
            new Entry(ProcessingMachineTests.FRIDGE, ProcessingMachineTests::fridgeProcessesBarkSolution),
            new Entry(ProcessingMachineTests.EXTRACTOR, ProcessingMachineTests::extractorProcessesWeedExtract),
            new Entry(ProcessingMachineTests.COMPRESSOR, ProcessingMachineTests::compressorProcessesLsdBottle),
            new Entry(ProcessingMachineTests.EXTRA_ITEMS, ProcessingMachineTests::machineRejectsExtraItems),
            new Entry(ProcessingMachineTests.IDLE, ProcessingMachineTests::idleMachineDoesNoWork),
            new Entry(ProcessingMachineTests.BROKEN, ProcessingMachineTests::brokenMachineDropsContents),
            new Entry(ProcessingMachineTests.PARKED, ProcessingMachineTests::parkedMachineRecipesRestored),
            new Entry(ProcessingMachineTests.MENUS, ProcessingMachineTests::processingMachineMenusBindToBlock),
            new Entry(ProcessingMachineTests.OLD_SAVE, ProcessingMachineTests::machineWithoutBlockEntityRecovers,
                    PROCESSING_MACHINE_MAX_TICKS),
            new Entry(ProcessingMachineTests.RECIPE_CHANGE, ProcessingMachineTests::machineRestartsOnRecipeChange),
            new Entry(ProcessingMachineTests.BUNSEN_BURNER, ProcessingMachineTests::bunsenBurnerProcessesOneRecipe),
            new Entry(ProcessingMachineTests.TRAY, ProcessingMachineTests::trayProcessesOneRecipe),
            new Entry(ProcessingMachineTests.HOPPER_JAM, ProcessingMachineTests::hopperFedMachinesNeverJam),
            new Entry(MashTubTests.HOPPER_EXTRA, MashTubTests::mashTubHopperKeepsExtraIngredient, MASH_TUB_MAX_TICKS),
            new Entry(MashTubTests.PARTIAL_ANY_ORDER, MashTubTests::mashingRecipeMatchesPartialSupplyInAnyOrder),
            new Entry(DryingTableTests.CONFIG_TIME, DryingTableTests::dryingTableTakesConfigTime, DRYING_MAX_TICKS),
            new Entry(DryingTableTests.ROOF, DryingTableTests::dryingTablePausesUnderRoof, DRYING_MAX_TICKS),
            new Entry(MachineBlockTests.BARREL_LOOKING_DOWN, MachineBlockTests::barrelPlacedLookingDownFacesSideways),
            new Entry(MachineBlockTests.VERTICAL_BARREL, MachineBlockTests::verticalBarrelTurnsSidewaysOnUse),
            new Entry(RecipeTests.FLUID_ONLY, RecipeTests::fluidOnlyRecipeLoadsAndMatches),
            new Entry(RecipeTests.FILL_OVERWRITE, RecipeTests::fillDoesNotReplaceOtherFluid),
            new Entry(RecipeTests.COCAINE_FILL, RecipeTests::cocaineFillRecipeReachable),
            new Entry(RecipeTests.MIXING, RecipeTests::mixingNeedsAllIngredients),
            new Entry(RecipeTests.COCAINE_POUR, RecipeTests::cocaineCupPoursIntoSyringe),
            new Entry(CropTests.GROWS_AND_DROPS, CropTests::everyCropGrowsAndDrops, CROP_MAX_TICKS),
            new Entry(CropTests.BONEMEAL, CropTests::bonemealAdvancesEveryCrop, CROP_MAX_TICKS),
            new Entry(CommandTests.SET_ADD_LOCK, CommandTests::drugSetAddLockUnlock),
            new Entry(CommandTests.BAD_INPUT, CommandTests::drugCommandsRejectBadInput),
            new Entry(CommandTests.HALLUCINATE_VOMIT, CommandTests::hallucinateAndVomit),
            new Entry(CommandTests.DOSE, CommandTests::drugDoseCommandAppliesTier),
            new Entry(CommandTests.ALIAS, CommandTests::drugCommandAcceptsAlias),
            new Entry(CommandTests.TOLERANCE, CommandTests::drugToleranceCommandSetsValue),
            new Entry(CommandTests.CLEAR, CommandTests::drugClearKeepsTolerance),
            new Entry(CommandTests.SUGGESTIONS, CommandTests::drugSuggestsSubstanceIds),
            new Entry(CommandTests.PERMISSION, CommandTests::drugCommandNeedsGamemasterPermission),
            new Entry(SubstanceTests.LOADED, SubstanceTests::substancesLoaded),
            new Entry(SubstanceTests.BLOTTER, SubstanceTests::blotterLooksUpLsdCommon),
            new Entry(SubstanceTests.BONG, SubstanceTests::bongLooksUpOffHand),
            new Entry(SubstanceTests.MALFORMED, SubstanceTests::malformedSubstanceFileIsSkipped),
            new Entry(SubstanceTests.PAYLOAD, SubstanceTests::definitionsPayloadRoundTrip),
            new Entry(SubstanceTests.SENT_ON_JOIN, SubstanceTests::definitionsSentOnJoin),
            new Entry(SubstanceTests.SOURIN_AIR, SubstanceTests::sourinAirAlsoDosesCaffeine),
            new Entry(SubstanceTests.PEYOTE_JOINT, SubstanceTests::peyoteJointAlsoDosesNicotine),
            new Entry(SubstanceTests.BREAKTHROUGH_SWITCH, SubstanceTests::serverEvaluatorHonoursSwitch, BREAKTHROUGH_MAX_TICKS),
            new Entry(DoseTests.SYNC_ON_CHANGE, DoseTests::doseSyncsOnlyOnChange),
            new Entry(DoseTests.RAPID_REDOSE, DoseTests::rapidRedoseSendsOnlyTierChanges),
            new Entry(DoseTests.RESPAWN, DoseTests::respawnClearsDosesKeepsTolerance),
            new Entry(DoseTests.LEGACY, DoseTests::legacyDrugStateMigrates),
            new Entry(DoseTests.LEGACY_SAME_SUBSTANCE, DoseTests::legacyDrugsOfOneSubstanceAllStop),
            new Entry(DoseTests.UNKNOWN_KEPT, DoseTests::unknownSubstanceInSavedStateIsKept),
            new Entry(DoseTests.SECONDARY, DoseTests::applyDoseAlsoDosesSecondary),
            new Entry(DoseTests.UNITS_WITHIN_TIER, DoseTests::doseSyncsUnitsWithinTier),
            new Entry(ItemDoseTests.EVERY_SOURCE, ItemDoseTests::everyFeatureSpecDoseItemDoses),
            new Entry(ItemDoseTests.THREE_RIPS, ItemDoseTests::threeBongRipsAreCommon),
            new Entry(ItemDoseTests.BOTTLE, ItemDoseTests::bottleIsHeavy),
            new Entry(ItemDoseTests.AYAHUASCA, ItemDoseTests::ayahuascaIsDrinkable),
            new Entry(ItemDoseTests.TOOLTIP, ItemDoseTests::potencyTooltipHasNoNumbers),
            new Entry(ItemDoseTests.EMPTY_HINT, ItemDoseTests::emptyBongShowsHint),
            new Entry(ItemDoseTests.WATER, ItemDoseTests::bongFillsFromWaterAndEmptiesAfterConfiguredUses),
            new Entry(ItemDoseTests.EMPTY_BONG, ItemDoseTests::emptyBongCannotBeSmoked),
            new Entry(ItemDoseTests.UNFERMENTED, ItemDoseTests::unfermentedDrinkGivesNoAlcohol),
            new Entry(EffectSourceTests.BRIDGE, EffectSourceTests::bridgeDrivesLegacyChannel),
            new Entry(EffectSourceTests.SERVER_SOURCE, EffectSourceTests::serverSourceReportsDosedPlayer),
            new Entry(EffectSourceTests.DEFAULTS, EffectSourceTests::sourcesReplaceLegacyDefaults),
            new Entry(EffectSourceTests.GAME_ONLY, EffectSourceTests::gameOnlyStatesWriteThroughLegacyMapping),
            new Entry(EffectSourceTests.PAYLOAD_KEEPS_BRIDGE, EffectSourceTests::payloadKeepsBridgedChannel),
            new Entry(EffectSourceTests.BRIDGE_RELEASE, EffectSourceTests::bridgeZeroesReleasedChannel),
            new Entry(ConsequenceTests.CROSS_TOLERANCE, ConsequenceTests::crossToleranceReducesMushrooms),
            new Entry(ConsequenceTests.DANGEROUS_PAIR, ConsequenceTests::dangerousPairDealsRespiratoryDamage),
            new Entry(ConsequenceTests.OPIOID_OVERDOSE, ConsequenceTests::opioidOverdoseLine),
            new Entry(ConsequenceTests.PSYCHEDELICS, ConsequenceTests::classicPsychedelicsNeverDealOverdoseDamage),
            new Entry(ConsequenceTests.CRAVING, ConsequenceTests::drugWearOffShowsCraving),
            new Entry(ConsequenceTests.SEIZURE, ConsequenceTests::seizureTriggersAtHeavyFlakka),
            new Entry(ConsequenceTests.NALOXONE, ConsequenceTests::naloxoneClearsOpioids),
            new Entry(ConsequenceTests.FUROSEMIDE, ConsequenceTests::furosemideFlushesStomach),
            new Entry(ConsequenceTests.UNSAFE_VOMITS, ConsequenceTests::unsafePairVomitsNeverKill),
            new Entry(ConsequenceTests.REAL_TICKS, ConsequenceTests::dangerousPairHurtsOnServerTicks, CONSEQUENCE_MAX_TICKS),
            new Entry(ConsequenceTests.STIMULANT_WAKES, ConsequenceTests::stimulantClearsSleepDeprivationOnServer),
            new Entry(ConsequenceTests.AFTER_EFFECTS_SAFE, ConsequenceTests::afterEffectsCarryNoRisk),
            new Entry(CounterfeitTests.LACED_PERC_30, CounterfeitTests::lacedPerc30RevealsOnlyAfterUse),
            new Entry(RestoredContentTests.SHROOMS_TAG, RestoredContentTests::shroomsTagResolvesBothItems),
            new Entry(RestoredContentTests.PEYOTE_SEEDS, RestoredContentTests::peyoteSeedsPlacePeyotePlant),
            new Entry(RestoredContentTests.KAVA, RestoredContentTests::kavaPlantDropsRoot),
            new Entry(RestoredContentTests.ERGOT, RestoredContentTests::matureWheatCanDropErgot),
            new Entry(RestoredContentTests.EVERY_USE, RestoredContentTests::everyItemHasAUse),
            new Entry(RestoredContentTests.POPPY, RestoredContentTests::shearsCutPoppyAndBottleCollectsOpium),
            new Entry(RestoredContentTests.SAN_PEDRO, RestoredContentTests::shearsTakeSanPedroCutting),
            new Entry(RestoredContentTests.SAN_PEDRO_STACK, RestoredContentTests::sanPedroGrowsOnItself),
            new Entry(RestoredContentTests.PLANT_LOOT, RestoredContentTests::restoredPlantLoot),
            new Entry(JuniperBoatTests.BOAT, JuniperBoatTests::juniperBoatPlacesOnWater),
            new Entry(JuniperBoatTests.CHEST_BOAT, JuniperBoatTests::juniperChestBoatKeepsItsChest),
            new Entry(JuniperBoatTests.TAGS, JuniperBoatTests::juniperBoatsHaveVanillaBoatTags),
            new Entry(JuniperBoatTests.DISPENSER, JuniperBoatTests::dispenserPlacesJuniperBoats),
            new Entry(SyntheticChainTests.CHAINS, SyntheticChainTests::everySyntheticChainCompletes),
            new Entry(SyntheticChainTests.MIXING, SyntheticChainTests::glassmeltAndAngelWashDiffer),
            new Entry(SyntheticChainTests.PRESSED, SyntheticChainTests::pressedFentanylPillIsLaced),
            new Entry(SyntheticChainTests.RIFT, SyntheticChainTests::closingRiftDropsSalt),
            new Entry(SyntheticChainTests.NBOME_TOOLTIP, SyntheticChainTests::nbomeBlotterTooltipIsBitter),
            new Entry(SyntheticChainTests.DISTILLED_SPIRIT, SyntheticChainTests::distilledWheatMakesSunshineSpirit),
            new Entry(SyntheticChainTests.SPIRIT_YIELD, SyntheticChainTests::sunshineSpiritYieldPerBucket),
            new Entry(SyntheticChainTests.LSA_YIELD, SyntheticChainTests::lsaBlotterYieldPerContainer),
            new Entry(BlotterSheetTests.TEAR, BlotterSheetTests::tearingTabLowersCount),
            new Entry(BlotterSheetTests.MODEL_STAGE, BlotterSheetTests::sheetModelStageMatchesCount),
            new Entry(BlotterSheetTests.LAST_TAB, BlotterSheetTests::lastTabRemovesSheet),
            new Entry(BlotterSheetTests.TAB_POTENCY, BlotterSheetTests::tabGivesCommonPotency),
            new Entry(BlotterSheetTests.NOT_EDIBLE, BlotterSheetTests::sheetCannotBeEaten),
            new Entry(BlotterSheetTests.FULL_INVENTORY, BlotterSheetTests::fullInventoryDropsTab),
            new Entry(BlotterSheetTests.CRAFTED_FULL, BlotterSheetTests::craftedSheetIsFull),
            new Entry(WorldgenLootTests.SAN_PEDRO_LOOT, WorldgenLootTests::sanPedroLootHasNoDuplicatePools),
            new Entry(WorldgenLootTests.JUNIPER_TAG, WorldgenLootTests::juniperTreeBiomeTagNotEmpty),
            new Entry(WorldgenLootTests.TILLED_PATCH, WorldgenLootTests::tilledPatchPlacesCrops),
            new Entry(WorldgenLootTests.UNTILLED_PATCH, WorldgenLootTests::untilledPatchesPlacePlants),
            new Entry(WorldgenLootTests.KAVA, WorldgenLootTests::jungleHasKavaPatch),
            new Entry(WorldgenLootTests.PSYCH_ORE, WorldgenLootTests::overworldHasPsychOre),
            new Entry(WorldgenLootTests.TEMPLE_CHEST, WorldgenLootTests::templeChestContainsModPool),
            new Entry(WorldgenLootTests.CHESTS_INJECTED, WorldgenLootTests::modChestTablesAreInjected),
            new Entry(WorldgenLootTests.GRASS_RYE, WorldgenLootTests::grassDropsRyeSeed),
            new Entry(WorldgenLootTests.INJECT_DUPLICATE, WorldgenLootTests::injectLootRejectsDuplicate),
            new Entry(WorldgenLootTests.TEMPLATE_PALETTES, WorldgenLootTests::villageTemplatesNameRegisteredBlocks),
            new Entry(WorldgenLootTests.VILLAGE_HOUSES, WorldgenLootTests::vanillaVillagePoolsHaveModHouses),
            new Entry(AdvancementTests.DOSE, AdvancementTests::doseGrantsDrugEffectsAdvancement),
            new Entry(AdvancementTests.WINE, AdvancementTests::wineGrantsDrinkWine),
            new Entry(AdvancementTests.MASH, AdvancementTests::mashDepositGrantsWashAdvancement),
            new Entry(AdvancementTests.VILLAGER, AdvancementTests::feedingVillagerGrantsAdvancement),
            new Entry(AdvancementTests.HANGOVER, AdvancementTests::hangoverGrantsAdvancement),
            new Entry(AdvancementTests.DRINK_ICONS, AdvancementTests::drinkIconsGrantTheirAdvancement),
            new Entry(AdvancementTests.DRYING, AdvancementTests::dryingAdvancementsNeedDriedItems),
            new Entry(VillagerTests.SHMOKESTACKZ_POI, VillagerTests::shmokestackzPoiIsDryingTable),
            new Entry(VillagerTests.DR_FLEUR_POI, VillagerTests::drFleurPoiIsCompoundExtractor),
            new Entry(VillagerTests.SHMOKESTACKZ_ALIAS, VillagerTests::shmokeStackzProfessionAliasResolves),
            new Entry(VillagerTests.TRADE_TABLES, VillagerTests::shmokestackzAndDrFleurTradesMatchFeatureSpec),
            new Entry(VillagerTests.PRESCRIPTIONS, VillagerTests::drFleurSellsPrescriptions),
            new Entry(VillagerTests.COUNTERFEIT, VillagerTests::dealerSellsCounterfeitPerc30),
            new Entry(VillagerTests.KAVA, VillagerTests::dealerSellsKavaBowl),
            new Entry(VillagerTests.PROFESSION_TEXTURES, VillagerTests::everyModProfessionHasVillagerAndZombieTextures),
            new Entry(VillagerTests.DRYING_WORK, VillagerTests::shmokestackzWorksTheDryingTable),
            new Entry(VillagerTests.WORK_PACKAGES, VillagerTests::dryingTableWorkBelongsToShmokestackz),
            new Entry(VillagerTests.DEALER_RESTOCK, VillagerTests::dealerRestocksAtMixingTable, RESTOCK_MAX_TICKS),
            new Entry(VillagerTests.STALE_POI, VillagerTests::staleModPoiRecordsRepairOnSectionLoad),
            new Entry(VillagerTests.CORRECT_POI, VillagerTests::correctModPoiRecordIsKeptOnSectionLoad),
            new Entry(HowToBookTests.TITLE_AND_PAGES, HowToBookTests::howToBookHasTitleAndPages),
            new Entry(HowToBookTests.DEALER_BOOKS, HowToBookTests::dealerSellsHowToBooks),
            new Entry(HowToBookTests.LOOT_TABLES, HowToBookTests::howToBookLootTablesGiveTheBook),
            new Entry(HowToBookTests.LOOT_CHESTS, HowToBookTests::howToBooksAreInTheirChests),
            new Entry(HowToBookTests.PAPER_BAG_MODEL, HowToBookTests::paperBagModelDataFollowsContents),
            new Entry(HowToBookTests.FLUID_MODEL, HowToBookTests::fluidContainersHoldCustomDataOnlyWhenFilled),
            new Entry(HowToBookTests.FLUID_SPRITE, HowToBookTests::filledSpritesKeyOnFluidContents));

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
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(OrangeSunshine.id("weed_joint")),
                "item orangesunshine:weed_joint is registered");
        helper.succeed();
    }

    /** Both clientbound payloads decode to the value that was encoded. */
    static void drugPayloadCodecRoundTrip(GameTestHelper helper) {
        assertRoundTrip(helper, MsgDrugProperties.STREAM_CODEC, MsgDrugProperties.sample());
        assertRoundTrip(helper, MsgHallucinate.STREAM_CODEC, MsgHallucinate.sample());
        helper.succeed();
    }

    // NeoForge deprecates this constructor in favour of its own overload, which common code cannot call.
    @SuppressWarnings("deprecation")
    private static <T> void assertRoundTrip(GameTestHelper helper, StreamCodec<RegistryFriendlyByteBuf, T> codec, T message) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        codec.encode(buf, message);
        helper.assertValueEqual(message, codec.decode(buf), "round trip");
        helper.assertValueEqual(0, buf.readableBytes(), "bytes left after decoding " + message.getClass().getSimpleName());
    }

    /** Drug state survives saving a player and loading the data into a fresh player (Review Focus 3). */
    static void drugPropertiesSaveLoadRoundTrip(GameTestHelper helper) {
        Player original = helper.makeMockPlayer(GameType.SURVIVAL);
        DrugProperties saved = DrugProperties.of(original);
        saved.setDrugValue(DrugType.LSD, LSD_DOSE);
        ((SimpleDrug) saved.getDrug(DrugType.LSD)).setActiveValue(LSD_ACTIVE);

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        original.saveWithoutId(output);
        CompoundTag playerData = output.buildResult();
        helper.assertTrue(playerData.contains("orangesunshine_drug_properties"), "player data has orangesunshine_drug_properties");

        Player reloaded = helper.makeMockPlayer(GameType.SURVIVAL);
        reloaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), playerData));
        DrugProperties loaded = DrugProperties.of(reloaded);
        SimpleDrug lsd = (SimpleDrug) loaded.getDrug(DrugType.LSD);
        helper.assertValueEqual(LSD_DOSE, lsd.getDesiredValue(), "LSD desired level after load");
        helper.assertValueEqual(LSD_ACTIVE, lsd.getActiveValue(), "LSD active level after load");
        helper.assertValueEqual(saved.toNbt(), loaded.toNbt(), "drug state after load");
        helper.succeed();
    }

    /**
     * A player who joins while under a drug receives the full drug state at once (Review Focus 2).
     * The mock player joins through {@code PlayerList.placeNewPlayer}, so the loader's real join
     * event fires. {@link RecordingNetworkHelper} records the sends, because a mock player has no client.
     */
    static void syncOnJoinSendsFullState(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        DrugProperties.of(player).setDrugValue(DrugType.LSD, LSD_DOSE);

        NetworkHelper network = Services.network();
        RecordingNetworkHelper recorder = new RecordingNetworkHelper(network);
        Services.overrideForTest(NetworkHelper.class, recorder);
        try {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
        } finally {
            Services.overrideForTest(NetworkHelper.class, network);
        }

        try {
            List<MsgDrugProperties> sent = recorder.sentTo(player, MsgDrugProperties.class);
            helper.assertValueEqual(1, sent.size(), "MsgDrugProperties payloads sent to the joining player");
            MsgDrugProperties message = sent.get(0);
            helper.assertValueEqual(player.getId(), message.entityId(), "entity id in the payload");
            helper.assertValueEqual(DrugProperties.of(player).toNbt(), message.compound(), "drug state in the payload");
            double lsdDose = message.compound().getCompoundOrEmpty("Drugs")
                    .getCompoundOrEmpty(DrugType.LSD.id().toString())
                    .getDoubleOr("effect", 0);
            helper.assertValueEqual(LSD_DOSE, lsdDose, "LSD dose in the payload");
        } finally {
            server.getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /**
     * The game copies a player into a new player object when they leave the End and when they
     * respawn after death ({@code PlayerList.respawn}). Leaving the End keeps the drug state, and
     * the client receives it. A respawn after death starts without drugs and keeps the substance
     * tolerance, and the client receives that state at once from the respawn hook (Review Focus 3,
     * ruling P3-R13). The mock player joins through {@code PlayerList.placeNewPlayer} like
     * {@link #syncOnJoinSendsFullState}, and {@link RecordingNetworkHelper} records the sends.
     */
    static void drugStateSurvivesRespawn(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        PlayerList players = server.getPlayerList();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer joined = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        DrugProperties.of(joined).setDrugValue(DrugType.LSD, LSD_DOSE);

        NetworkHelper network = Services.network();
        RecordingNetworkHelper recorder = new RecordingNetworkHelper(network);
        Services.overrideForTest(NetworkHelper.class, recorder);
        ServerPlayer current = joined;
        try {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            players.placeNewPlayer(connection, joined, cookie);

            ServerPlayer leftEnd = players.respawn(joined, true, Entity.RemovalReason.CHANGED_DIMENSION);
            current = leftEnd;
            helper.assertTrue(leftEnd != joined, "leaving the End creates a new player object");
            helper.assertValueEqual(LSD_DOSE, lsdDose(leftEnd), "LSD dose after leaving the End");
            List<MsgDrugProperties> sent = recorder.sentTo(leftEnd, MsgDrugProperties.class);
            helper.assertTrue(!sent.isEmpty(), "MsgDrugProperties sent to the player after leaving the End");
            helper.assertValueEqual(DrugProperties.of(leftEnd).toNbt(), sent.get(sent.size() - 1).compound(),
                    "drug state in the last payload after leaving the End");

            int lsd = SubstanceManager.current().indexOf(OrangeSunshine.id("lsd"));
            long time = helper.getLevel().getGameTime();
            DoseEngine.applyDose(leftEnd, new DoseLookup(lsd, Route.SUBLINGUAL, PotencyTier.COMMON, List.of()));
            DrugProperties.of(leftEnd).getSubstances().setTolerance(lsd, DEATH_TOLERANCE, time);

            ServerPlayer respawned = players.respawn(leftEnd, false, Entity.RemovalReason.KILLED);
            current = respawned;
            helper.assertValueEqual(0.0, lsdDose(respawned), "LSD dose after respawning from death");
            List<MsgDrugProperties> afterDeath = recorder.sentTo(respawned, MsgDrugProperties.class);
            helper.assertTrue(!afterDeath.isEmpty(), "MsgDrugProperties sent to the player after respawning from death");
            MsgDrugProperties last = afterDeath.get(afterDeath.size() - 1);
            helper.assertValueEqual(respawned.getId(), last.entityId(), "entity id in the last payload after respawning from death");
            SubstanceState received = DoseTests.received(last);
            helper.assertValueEqual(0, DoseTests.activeSubstances(received),
                    "active substances in the last payload after respawning from death");
            helper.assertValueEqual(DEATH_TOLERANCE, received.tolerance(lsd, time),
                    "lsd tolerance in the last payload after respawning from death");
        } finally {
            Services.overrideForTest(NetworkHelper.class, network);
            players.remove(current);
        }
        helper.succeed();
    }

    private static double lsdDose(Player player) {
        return ((SimpleDrug) DrugProperties.of(player).getDrug(DrugType.LSD)).getDesiredValue();
    }

    /** Every recipe file of the mod loads (a file that fails to parse is skipped by the recipe manager). */
    static void allRecipesLoad(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<Identifier> loaded = server.getRecipeManager().getRecipes().stream()
                .map(recipe -> recipe.id().identifier())
                .filter(PSGameTests::isOurs)
                .toList();
        List<Identifier> missing = new ArrayList<>(modFiles(server, FileToIdConverter.registry(Registries.RECIPE)));
        missing.removeAll(loaded);
        helper.assertTrue(missing.isEmpty(), "recipes that did not load: " + missing);
        helper.assertTrue(loaded.size() == EXPECTED_RECIPE_COUNT,
                "loaded " + loaded.size() + " orangesunshine recipes, expected " + EXPECTED_RECIPE_COUNT);
        helper.succeed();
    }

    /**
     * Feature spec 9.2 and 9.3 against the recipe manager: every recipe id of
     * {@link FeatureSpecIds#FEATURE_SPEC_RECIPES} loads, no other {@code orangesunshine} recipe
     * loads, and none of {@link FeatureSpecIds#REMOVED_RECIPES} loads.
     */
    static void featureSpecRecipeIdsLoaded(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Set<String> loaded = new TreeSet<>();
        server.getRecipeManager().getRecipes().stream()
                .map(recipe -> recipe.id().identifier())
                .filter(PSGameTests::isOurs)
                .forEach(id -> loaded.add(id.getPath()));
        Set<String> spec = new TreeSet<>(FeatureSpecIds.FEATURE_SPEC_RECIPES);
        helper.assertTrue(spec.size() == FeatureSpecIds.FEATURE_SPEC_RECIPES.size(), "FEATURE_SPEC_RECIPES lists an id twice");
        Set<String> missing = new TreeSet<>(spec);
        missing.removeAll(loaded);
        Set<String> extra = new TreeSet<>(loaded);
        extra.removeAll(spec);
        Set<String> removed = new TreeSet<>(FeatureSpecIds.REMOVED_RECIPES);
        removed.retainAll(loaded);
        List<String> problems = new ArrayList<>();
        if (!missing.isEmpty()) {
            problems.add("feature spec 9.2 recipes that did not load: " + missing);
        }
        if (!extra.isEmpty()) {
            problems.add("loaded recipes that feature spec 9.2 does not list: " + extra);
        }
        if (!removed.isEmpty()) {
            problems.add("feature spec 9.3 removed recipes that loaded: " + removed);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Every {@code item} and {@code via} id in every substance file ({@code data/orangesunshine/substance})
     * is a registered item. The substance loader keeps a source whose item is not registered, so a
     * wrong id would only show as a dose that nothing applies.
     */
    static void everySubstanceSourceItemIsRegistered(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        FileToIdConverter lister = FileToIdConverter.json(SubstanceManager.DIRECTORY);
        Map<String, String> problems = new java.util.TreeMap<>();
        int files = 0;
        int ids = 0;
        int fluidSources = 0;
        java.util.Set<String> fluidIds = new java.util.TreeSet<>();
        for (Map.Entry<Identifier, net.minecraft.server.packs.resources.Resource> file
                : lister.listMatchingResources(server.getResourceManager()).entrySet()) {
            if (!isOurs(file.getKey())) {
                continue;
            }
            files++;
            String substance = lister.fileToId(file.getKey()).getPath();
            JsonElement json;
            try (java.io.Reader reader = file.getValue().openAsReader()) {
                json = JsonParser.parseReader(reader);
            } catch (java.io.IOException | RuntimeException e) {
                problems.put(substance, "cannot be read: " + e);
                continue;
            }
            List<String[]> found = new ArrayList<>();
            collectSourceIds(json, found);
            for (String[] entry : found) {
                Identifier id = Identifier.tryParse(entry[1]);
                if (entry[0].equals("fluid")) {
                    fluidSources++;
                    fluidIds.add(entry[1]);
                    if (SimpleFluid.byId(id).isEmpty()) {
                        problems.put(substance + "/" + entry[0] + " " + entry[1], "is not a registered fluid");
                    }
                    continue;
                }
                ids++;
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
                    problems.put(substance + "/" + entry[0] + " " + entry[1], "is not a registered item");
                }
            }
        }
        helper.assertTrue(files == EXPECTED_SUBSTANCE_FILES, "read " + files + " substance files, expected " + EXPECTED_SUBSTANCE_FILES);
        helper.assertTrue(ids > 0, "the substance files name no item or via id");
        helper.assertTrue(fluidSources > 0, "the substance files name no fluid source");
        helper.assertTrue(problems.isEmpty(), problems.size() + " substance source ids are not registered: " + problems);
        OrangeSunshine.LOGGER.info("[every_substance_source_item_is_registered] {} files, {} item and via ids, {} fluid sources over {} fluid ids, all registered",
                files, ids, fluidSources, fluidIds.size());
        helper.succeed();
    }

    /** The {@code item}, {@code via} and {@code fluid} values (key, id) of every object in {@code node}. */
    private static void collectSourceIds(JsonElement node, List<String[]> out) {
        if (node.isJsonObject()) {
            node.getAsJsonObject().entrySet().forEach(entry -> {
                if ((entry.getKey().equals("item") || entry.getKey().equals("via") || entry.getKey().equals("fluid"))
                        && entry.getValue().isJsonPrimitive()) {
                    out.add(new String[] {entry.getKey(), entry.getValue().getAsString()});
                } else {
                    collectSourceIds(entry.getValue(), out);
                }
            });
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectSourceIds(element, out));
        }
    }

    /**
     * Every loot table file of the mod loads and passes the vanilla loot validation (which logs
     * problems such as {@code Unreachable entry} only as warnings), and every block of the mod that
     * has a loot table key has a loaded (not empty) loot table, except {@link #BLOCKS_WITHOUT_LOOT_TABLE}.
     */
    static void allLootTablesLoad(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ReloadableServerRegistries.Holder registries = server.reloadableRegistries();
        List<String> problems = new ArrayList<>();
        List<Identifier> files = modFiles(server, FileToIdConverter.registry(Registries.LOOT_TABLE));
        if (files.isEmpty()) {
            problems.add("no loot table files in data/orangesunshine/loot_table");
        }
        for (Identifier id : files) {
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, id);
            LootTable table = registries.getLootTable(key);
            if (table == LootTable.EMPTY) {
                problems.add("loot table " + id + " did not load");
                continue;
            }
            ProblemReporter.Collector collector = new ProblemReporter.Collector();
            LootDataType.TABLE.runValidation(new ValidationContext(collector, LootContextParamSets.ALL_PARAMS, registries.lookup()), key, table);
            collector.forEach((path, problem) -> problems.add("loot table " + id + " " + path + ": " + problem.description()));
        }
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
            if (!isOurs(blockId)) {
                continue;
            }
            block.getLootTable().ifPresent(key -> {
                boolean loaded = registries.getLootTable(key) != LootTable.EMPTY;
                boolean known = BLOCKS_WITHOUT_LOOT_TABLE.containsKey(blockId.getPath());
                if (!loaded && !known) {
                    problems.add("block " + blockId + " has no loot table " + key.identifier());
                } else if (loaded && known) {
                    problems.add("block " + blockId + " has a loot table now, remove it from BLOCKS_WITHOUT_LOOT_TABLE");
                }
            });
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /** Every advancement file of the mod loads and is part of the advancement tree (its parent loaded too). */
    static void allAdvancementsLoad(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<Identifier> files = modFiles(server, FileToIdConverter.registry(Registries.ADVANCEMENT));
        List<Identifier> missing = files.stream()
                .filter(id -> server.getAdvancements().get(id) == null || server.getAdvancements().tree().get(id) == null)
                .toList();
        helper.assertTrue(!files.isEmpty(), "no advancement files in data/orangesunshine/advancement");
        helper.assertTrue(missing.isEmpty(), "advancements that did not load: " + missing);
        helper.succeed();
    }

    /**
     * Every structure template of the mod loads and is not empty, and every single-template
     * element of the mod's template pools names a template that exists.
     */
    static void allStructureTemplatesLoad(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        StructureTemplateManager templates = server.getStructureManager();
        List<String> problems = new ArrayList<>();
        List<Identifier> files = modFiles(server, new FileToIdConverter("structure", ".nbt"));
        if (files.isEmpty()) {
            problems.add("no structure templates in data/orangesunshine/structure");
        }
        for (Identifier id : files) {
            Optional<StructureTemplate> template = templates.get(id);
            if (template.isEmpty() || template.get().getSize().equals(Vec3i.ZERO)) {
                problems.add("structure " + id + " did not load");
            }
        }
        server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).listElements()
                .filter(pool -> isOurs(pool.key().identifier()))
                .forEach(pool -> pool.value().getTemplates().forEach(element -> {
                    if (element.getFirst() instanceof SinglePoolElement single
                            && templates.get(single.getTemplateLocation()).isEmpty()) {
                        problems.add("template pool " + pool.key().identifier() + " names missing structure "
                                + single.getTemplateLocation());
                    }
                }));
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /** A grid that only holds dirt matches no crafting recipe, and no recipe throws while matching. */
    static void craftingDirtGridMatchesNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager recipes = level.getServer().getRecipeManager();
        for (int size : new int[] {1, 3}) {
            List<ItemStack> dirt = new ArrayList<>();
            for (int i = 0; i < size * size; i++) {
                dirt.add(new ItemStack(Items.DIRT));
            }
            Optional<RecipeHolder<CraftingRecipe>> found = recipes.getRecipeFor(RecipeType.CRAFTING,
                    CraftingInput.of(size, size, dirt), level);
            helper.assertTrue(found.isEmpty(),
                    size + "x" + size + " dirt grid matched " + found.map(RecipeHolder::id).orElse(null));
        }
        helper.succeed();
    }

    /**
     * Every crafting recipe of the mod's own serializers matches a grid built from its own declared
     * ingredients (and fluids), the recipe manager returns that recipe for the grid (or the recipe
     * in {@link #SHADOWED_CRAFTING_RECIPES}), and the recipe assembles a result. A fill recipe's
     * receptical goes last in the grid, so the result must come from the declared receptical and
     * not from the first fluid container (such as a water bucket).
     */
    static void customCraftingRecipesMatchOwnInputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager recipes = level.getServer().getRecipeManager();
        List<String> problems = new ArrayList<>();
        Set<String> withoutGrid = new TreeSet<>();
        Set<String> checked = new TreeSet<>();
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            Identifier id = holder.id().identifier();
            if (!isOurs(id) || !(holder.value() instanceof CraftingRecipe recipe)
                    || recipe.getType() != RecipeType.CRAFTING
                    || !isOurs(BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer()))) {
                continue;
            }
            try {
                Optional<CraftingInput> grid = ownGrid(recipe);
                if (grid.isEmpty()) {
                    withoutGrid.add(id.getPath());
                    continue;
                }
                checked.add(id.getPath());
                CraftingInput input = grid.get();
                if (!recipe.matches(input, level)) {
                    problems.add(id + ": does not match its own grid " + input.items());
                    continue;
                }
                String found = recipes.getRecipeFor(RecipeType.CRAFTING, input, level)
                        .map(match -> match.id().identifier())
                        .map(match -> isOurs(match) ? match.getPath() : match.toString())
                        .orElse("nothing");
                String expected = SHADOWED_CRAFTING_RECIPES.getOrDefault(id.getPath(), id.getPath());
                if (!found.equals(expected)) {
                    problems.add(id + ": the recipe manager returns " + found + " for the grid " + input.items()
                            + ", expected " + expected);
                }
                ItemStack result = recipe.assemble(input, level.registryAccess());
                if (result.isEmpty()) {
                    problems.add(id + ": assembled an empty stack");
                } else if (recipe instanceof FillRecepticalRecipe fill
                        && (MutableFluidContainer.of(result).getFluid() != fill.getOutputFluid().fluid()
                            || !fill.getReceptical().map(receptical -> receptical.test(result)).orElse(true))) {
                    problems.add(id + ": assembled " + result + " " + FluidContainer.getCustomData(result)
                            + ", not the declared receptical filled with " + fill.getOutputFluid().fluid().getId());
                }
            } catch (RuntimeException e) {
                problems.add(id + ": threw " + e);
            }
        }
        if (checked.isEmpty()) {
            problems.add("no orangesunshine crafting recipes of the mod's own serializers loaded");
        }
        if (!checked.containsAll(SHADOWED_CRAFTING_RECIPES.keySet())) {
            problems.add("SHADOWED_CRAFTING_RECIPES names recipes that were not checked: "
                    + SHADOWED_CRAFTING_RECIPES.keySet());
        }
        if (!withoutGrid.equals(new TreeSet<>(CRAFTING_RECIPES_WITHOUT_OWN_GRID.keySet()))) {
            problems.add("recipes without an own grid are " + withoutGrid + ", expected "
                    + new TreeSet<>(CRAFTING_RECIPES_WITHOUT_OWN_GRID.keySet()));
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * The LSA blotter needs morning glory extract with distillation 2. The game stores a fluid
     * attribute as an int tag, so the recipe's attribute must decode as an int tag too.
     */
    static void lsaBlotterMatchesDistilledFluid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Optional<RecipeHolder<?>> holder = level.getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, OrangeSunshine.id("lsa_blotter")));
        helper.assertTrue(holder.isPresent(), "recipe orangesunshine:lsa_blotter is loaded");
        helper.assertTrue(holder.get().value() instanceof FluidAwareShapelessRecipe,
                "orangesunshine:lsa_blotter is a shapeless fluid recipe");
        FluidAwareShapelessRecipe recipe = (FluidAwareShapelessRecipe) holder.get().value();
        OptionalFluidIngredient extract = recipe.getFluidAwareIngredients().get(1);

        ItemStack distilled = cupOfMorningGloryExtract(2);
        ItemStack undistilled = cupOfMorningGloryExtract(1);
        helper.assertTrue(extract.test(distilled), "a cup with distillation 2 matches the ingredient "
                + extract + "; cup data " + FluidContainer.getCustomData(distilled));
        helper.assertTrue(!extract.test(undistilled), "a cup with distillation 1 does not match the ingredient");
        helper.assertTrue(recipe.matches(CraftingInput.of(2, 1, List.of(new ItemStack(Items.PAPER), distilled)), level),
                "paper and a cup with distillation 2 match the recipe");
        helper.succeed();
    }

    /** The game rule is registered through the game rule registry, without reflection. */
    static void sleepDeprivationGameRuleRegistered(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.GAME_RULE.containsKey(Identifier.parse(PSGameRules.DO_SLEEP_DEPRIVATION_NAME)),
                "game rule " + PSGameRules.DO_SLEEP_DEPRIVATION_NAME + " is registered");
        helper.assertValueEqual(PSGameRules.DO_SLEEP_DEPRIVATION_DEFAULT,
                helper.getLevel().getGameRules().get(PSGameRules.sleepDeprivationRule()), "sleep deprivation game rule value");
        helper.succeed();
    }

    /**
     * The juniper wood and block set types are registered, and each juniper sign block creates its
     * block entity: the loader API added the blocks to the vanilla sign block entity types. A block
     * entity for a block outside its type's valid blocks throws in its constructor.
     */
    static void juniperSignsHaveBlockEntities(GameTestHelper helper) {
        helper.assertTrue(WoodType.values().anyMatch(type -> type == PSWoodTypes.JUNIPER), "juniper wood type is registered");
        helper.assertTrue(BlockSetType.values().anyMatch(type -> type == PSWoodTypes.JUNIPER_SET), "juniper block set type is registered");
        Map<Block, BlockEntityType<?>> signs = Map.of(
                PSBlocks.JUNIPER_SIGN, BlockEntityType.SIGN,
                PSBlocks.JUNIPER_WALL_SIGN, BlockEntityType.SIGN,
                PSBlocks.JUNIPER_HANGING_SIGN, BlockEntityType.HANGING_SIGN,
                PSBlocks.JUNIPER_WALL_HANGING_SIGN, BlockEntityType.HANGING_SIGN);
        signs.forEach((block, type) -> {
            String name = BuiltInRegistries.BLOCK.getKey(block).toString();
            helper.assertTrue(type.isValid(block.defaultBlockState()), name + " is a valid block of its block entity type");
            BlockEntity blockEntity = ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            helper.assertTrue(blockEntity != null && blockEntity.getType() == type, name + " creates its block entity");
        });
        helper.succeed();
    }

    /** Every mixing table state maps to the drug dealer POI type (judgment call 4). */
    static void drugDealerPoiIsMixingTable(GameTestHelper helper) {
        VillagerTests.assertPoi(helper, PSBlocks.MIXING_TABLE, PSTradeOffers.DRUG_DEALER_POI);
        helper.succeed();
    }

    /**
     * A drug addict has no job site, and vanilla {@code ResetProfession} would make it jobless on the
     * next brain tick. The ResetProfession mixin keeps the profession on both loaders.
     * {@link #joblessFarmerLosesProfession} is the control: in the same layout and tick budget a
     * vanilla profession is lost, so this test fails when the mixin does not apply.
     */
    static void drugAddictKeepsProfessionWithoutJobSite(GameTestHelper helper) {
        Villager villager = spawnJoblessVillager(helper, PSTradeOffers.DRUG_ADDICT_PROFESSION);
        helper.runAfterDelay(ADDICT_CHECK_DELAY_TICKS, () -> {
            assertEntityTicking(helper, villager);
            helper.assertTrue(villager.getVillagerData().profession().is(PSTradeOffers.DRUG_ADDICT_PROFESSION),
                    "villager is still a drug addict, got " + villager.getVillagerData().profession().getRegisteredName());
            helper.succeed();
        });
    }

    /**
     * The control of {@link #drugAddictKeepsProfessionWithoutJobSite}: a level 1 farmer without
     * experience or job site becomes jobless through vanilla {@code ResetProfession}.
     */
    static void joblessFarmerLosesProfession(GameTestHelper helper) {
        Villager villager = spawnJoblessVillager(helper, VillagerProfession.FARMER);
        helper.runAfterDelay(ADDICT_CHECK_DELAY_TICKS, () -> {
            assertEntityTicking(helper, villager);
            helper.assertTrue(villager.getVillagerData().profession().is(VillagerProfession.NONE),
                    "a farmer without job site lost its profession, got " + villager.getVillagerData().profession().getRegisteredName());
            helper.succeed();
        });
    }

    /**
     * Spawns a level 1 villager without experience on the test origin column, the only column
     * whose chunk ticks entities on both loaders (see {@link #entityInModFluidBehavesLikeWater}).
     * Glass around it keeps it there.
     */
    private static Villager spawnJoblessVillager(GameTestHelper helper, ResourceKey<VillagerProfession> profession) {
        BlockPos pos = new BlockPos(0, 2, 0);
        helper.setBlock(pos.below(), Blocks.GLASS);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(pos.relative(side), Blocks.GLASS);
            helper.setBlock(pos.relative(side).above(), Blocks.GLASS);
        }
        Villager villager = helper.spawn(EntityType.VILLAGER, pos);
        villager.setVillagerData(villager.getVillagerData()
                .withProfession(helper.getLevel().registryAccess(), profession)
                .withLevel(1));
        villager.setVillagerXp(0);
        villager.refreshBrain(helper.getLevel());
        return villager;
    }

    private static void assertEntityTicking(GameTestHelper helper, Entity entity) {
        helper.assertTrue(helper.getLevel().isPositionEntityTicking(entity.blockPosition()),
                "the " + entity.getType().builtInRegistryHolder().getRegisteredName() + " is in an entity-ticking chunk");
    }

    /** The mod's commands are registered on the server. */
    static void drugCommandRegistered(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("drug") != null,
                "command /drug is registered");
        helper.succeed();
    }

    /**
     * Every item of {@link PSGameplay#FUELS} burns for its time. Fabric builds the level's fuel
     * values through its fuel event, NeoForge from the {@code neoforge:furnace_fuels} data map.
     */
    // NeoForge deprecates burnDuration in favour of ItemStack.getBurnTime, which common code cannot
    // call. Its default implementation returns burnDuration.
    @SuppressWarnings("deprecation")
    static void fuelRegistered(GameTestHelper helper) {
        FuelValues fuelValues = helper.getLevel().fuelValues();
        List<String> problems = new ArrayList<>();
        for (PSGameplay.Fuel fuel : PSGameplay.FUELS) {
            int burnTicks = fuelValues.burnDuration(new ItemStack(PSGameplay.item(fuel.item())));
            if (burnTicks != fuel.burnTicks()) {
                problems.add(fuel.item() + " burns " + burnTicks + " ticks, expected " + fuel.burnTicks());
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * A player who uses an item of {@link PSGameplay#COMPOSTABLES} on an empty composter raises it
     * to level 1 (the first item always counts if its chance is above 0). The composter reads
     * vanilla's compost chances on Fabric and the {@code neoforge:compostables} data map on NeoForge.
     */
    static void compostRegistered(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (PSGameplay.Compostable compostable : PSGameplay.COMPOSTABLES) {
            helper.setBlock(pos, Blocks.COMPOSTER);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSGameplay.item(compostable.item())));
            helper.useBlock(pos, player);
            helper.assertValueEqual(1, helper.getBlockState(pos).getValue(ComposterBlock.LEVEL),
                    "composter level after composting " + compostable.item());
        }
        helper.succeed();
    }

    /** Every block of {@link PSGameplay#flammables()} has its fire odds. */
    static void flammableBlocksRegistered(GameTestHelper helper) {
        FireBlockInvoker fire = (FireBlockInvoker) Blocks.FIRE;
        List<String> problems = new ArrayList<>();
        for (PSGameplay.Flammable flammable : PSGameplay.flammables()) {
            BlockState state = flammable.block().defaultBlockState();
            int igniteOdds = fire.orangesunshine$getIgniteOdds(state);
            int burnOdds = fire.orangesunshine$getBurnOdds(state);
            if (igniteOdds != flammable.igniteOdds() || burnOdds != flammable.burnOdds()) {
                problems.add(BuiltInRegistries.BLOCK.getKey(flammable.block()) + " has ignite/burn odds " + igniteOdds + "/" + burnOdds
                        + ", expected " + flammable.igniteOdds() + "/" + flammable.burnOdds());
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /** A player's axe strips every log of {@link PSGameplay#strippables()} and keeps its axis. */
    static void strippableLogsRegistered(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (PSGameplay.Strippable strippable : PSGameplay.strippables()) {
            helper.setBlock(pos, strippable.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            helper.useBlock(pos, player);
            helper.assertBlockState(pos, strippable.stripped().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        helper.succeed();
    }

    /** Every placed feature that the mod can add to biomes is loaded from the data pack. */
    static void placedFeaturesExist(GameTestHelper helper) {
        Registry<PlacedFeature> placedFeatures = helper.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        List<ResourceKey<PlacedFeature>> missing = PSWorldGen.ALL_PLACED.stream()
                .filter(key -> placedFeatures.get(key).isEmpty())
                .toList();
        helper.assertTrue(missing.isEmpty(), "placed features that did not load: " + missing);
        helper.succeed();
    }

    /**
     * The loader's biome API added the sulfur ore to plains. Fabric's biome modifications and
     * NeoForge's biome modifiers both change what {@link Biome#getGenerationSettings()} returns.
     */
    static void plainsHasSulfurOre(GameTestHelper helper) {
        Biome plains = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getValueOrThrow(Biomes.PLAINS);
        List<HolderSet<PlacedFeature>> steps = plains.getGenerationSettings().features();
        int ores = GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
        helper.assertTrue(steps.size() > ores
                && steps.get(ores).stream().anyMatch(feature -> feature.is(ModPlacedFeatures.SULFUR_ORE_PLACED_KEY)),
                "plains generates " + ModPlacedFeatures.SULFUR_ORE_PLACED_KEY.identifier() + " in step UNDERGROUND_ORES");
        helper.succeed();
    }

    /**
     * A level 1 drug dealer gets trades that sell the mod's items. The villager reads the trade
     * table that the loader merged: Fabric API changes it at once, NeoForge rebuilds it from
     * {@code VillagerTradesEvent} when the server loads its data.
     */
    static void dealerTradesPresent(GameTestHelper helper) {
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(1, 2, 1));
        villager.setVillagerData(villager.getVillagerData()
                .withProfession(helper.getLevel().registryAccess(), PSTradeOffers.DRUG_DEALER_PROFESSION)
                .withLevel(1));
        MerchantOffers offers = villager.getOffers();
        helper.assertTrue(!offers.isEmpty(), "a level 1 drug dealer has trades");
        for (MerchantOffer offer : offers) {
            helper.assertTrue(isOurs(BuiltInRegistries.ITEM.getKey(offer.getResult().getItem())),
                    "a level 1 drug dealer sells " + offer.getResult());
        }
        helper.succeed();
    }

    /**
     * Every mod fluid block places the mod's own fluid: level 0 gives the source fluid, level 1
     * the flowing fluid. The source is in the {@code minecraft:water} fluid tag unless
     * {@link #FLUIDS_OUTSIDE_WATER_TAG} lists it. The fluid is removed in the same tick, so it
     * never spreads.
     */
    static void placedModFluidsKeepTheirFluid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        int placed = 0;
        Set<String> outsideWaterTag = new TreeSet<>();
        for (SimpleFluid fluid : SimpleFluid.all()) {
            if (fluid.isEmpty()) {
                continue;
            }
            BlockState block = fluid.getPhysical().getBlock().defaultBlockState();
            helper.setBlock(pos, block);
            FluidState source = helper.getLevel().getFluidState(helper.absolutePos(pos));
            helper.assertTrue(source.getType() == fluid.getPhysical().getStandingFluid() && source.isSource(),
                    "placing " + fluid.getId() + " gives its source fluid, got " + source);
            if (!source.is(FluidTags.WATER)) {
                outsideWaterTag.add(fluid.getId().getPath());
            }
            helper.setBlock(pos, block.setValue(LiquidBlock.LEVEL, 1));
            FluidState flowing = helper.getLevel().getFluidState(helper.absolutePos(pos));
            helper.assertTrue(flowing.getType() == fluid.getPhysical().getFlowingFluid() && !flowing.isSource(),
                    "placing " + fluid.getId() + " at level 1 gives its flowing fluid, got " + flowing);
            helper.setBlock(pos, Blocks.AIR);
            placed++;
        }
        helper.assertTrue(placed > 0, "mod fluids were placed");
        helper.assertValueEqual(new TreeSet<>(FLUIDS_OUTSIDE_WATER_TAG), outsideWaterTag, "mod fluids outside the water tag");
        helper.succeed();
    }

    /**
     * An entity in a mod fluid behaves as in water: it counts as in water (water movement and
     * swimming use this), and under the surface it loses air (drowning). A mock player gets one
     * base tick, and a mob without AI is ticked by the level. A glass shaft holds two wheat fluid
     * sources. On NeoForge each mod fluid has its own fluid type, so this checks that type stays
     * water-like.
     *
     * <p>The shaft stands on the test origin column (x 0, z 0). GameTest force-loads only the
     * chunks of the test structure, and only there do entities tick. NeoForge's structure
     * ({@code minecraft:empty}) is one block, so a mob one block off the origin can sit in a
     * neighbouring chunk that is loaded but not entity-ticking, and the level never ticks it.
     */
    static void entityInModFluidBehavesLikeWater(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(0, 2, 0);
        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 4; y++) {
                for (int z = -1; z <= 1; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.GLASS);
                }
            }
        }
        BlockState fluid = PSFluids.WHEAT.getPhysical().getBlock().defaultBlockState();
        helper.setBlock(bottom, fluid);
        helper.setBlock(bottom.above(), fluid);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(bottom)));
        player.baseTick();
        helper.assertTrue(player.isInWater(), "a player standing in wheat fluid is in water");
        helper.assertTrue(player.getAirSupply() < player.getMaxAirSupply(), "a player under wheat fluid loses air");

        Mob mob = helper.spawnWithNoFreeWill(EntityType.PIG, bottom);
        int startAir = mob.getAirSupply();
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getLevel().isPositionEntityTicking(mob.blockPosition()),
                    "the pig is in an entity-ticking chunk");
            helper.assertTrue(mob.isInWater(), "a pig in wheat fluid is in water");
            helper.assertTrue(mob.getAirSupply() < startAir, "a pig under wheat fluid loses air");
        });
    }

    private static ItemStack cupOfMorningGloryExtract(int distillation) {
        ItemStack cup = new ItemStack(PSItems.STONE_CUP);
        ItemStack filled = FluidContainer.of(cup).toMutable(cup)
                .withFluid(PSFluids.MORNING_GLORY_EXTRACT)
                .withLevel(Integer.MAX_VALUE)
                .asStack();
        return ChemicalExtractFluid.DISTILLATION.set(filled, distillation);
    }

    /**
     * The mod's creative tabs build their contents without an error, and each one has items and
     * no stack twice. The mod tabs fill themselves through their display items. A loader hook
     * that adds the same stacks again makes NeoForge throw "already exists in the tab's list",
     * and the creative inventory crashes the client when it opens.
     */
    static void creativeTabsBuildWithoutDuplicates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        try {
            // The tab cache skips a build with unchanged parameters, so build with both
            // permission values: at least one of the two calls builds every tab.
            CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), false, level.registryAccess());
            CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        } catch (RuntimeException e) {
            throw helper.assertionException("building the creative tab contents threw " + e);
        }
        for (ResourceKey<CreativeModeTab> key : List.of(PSItemGroups.GENERAL, PSItemGroups.DRINKS)) {
            List<ItemStack> items = List.copyOf(BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key).getDisplayItems());
            helper.assertTrue(!items.isEmpty(), "creative tab " + key.identifier() + " has items");
            for (int i = 0; i < items.size(); i++) {
                for (int j = i + 1; j < items.size(); j++) {
                    helper.assertTrue(!ItemStack.isSameItemSameComponents(items.get(i), items.get(j)),
                            "creative tab " + key.identifier() + " lists " + items.get(i) + " twice");
                }
            }
        }
        helper.succeed();
    }

    /**
     * The client builds each machine menu from the block position that the server sends with
     * the open-screen packet. The test writes the data with the codec the server uses, builds the
     * menu through the loader's client path, and checks that it binds to the block entity at
     * that position.
     */
    static void dryingTableMenuBindsToBlock(GameTestHelper helper) {
        BlockPos pos = placeMachine(helper, PSBlocks.DRYING_TABLE);
        DryingTableBlockEntity blockEntity = helper.getBlockEntity(pos, DryingTableBlockEntity.class);
        DryingTableScreenHandler menu = clientMenu(helper, PSScreenHandlers.DRYING_TABLE,
                PSScreenHandlers.BlockPosData.STREAM_CODEC, new PSScreenHandlers.BlockPosData(helper.absolutePos(pos)));
        helper.assertTrue(menu.getSlot(0).container == blockEntity, "the drying table menu binds to the block entity");
        helper.succeed();
    }

    static void mortarPestleMenuBindsToBlock(GameTestHelper helper) {
        BlockPos pos = placeMachine(helper, PSBlocks.MORTAR_PESTLE);
        MortarPestleBlockEntity blockEntity = helper.getBlockEntity(pos, MortarPestleBlockEntity.class);
        MortarPestleScreenHandler menu = clientMenu(helper, PSScreenHandlers.MORTAR_PESTLE,
                PSScreenHandlers.BlockPosData.STREAM_CODEC, new PSScreenHandlers.BlockPosData(helper.absolutePos(pos)));
        helper.assertTrue(menu.blockEntity == blockEntity, "the mortar and pestle menu has the block entity");
        helper.assertTrue(menu.getSlot(0).container == blockEntity, "the mortar and pestle menu binds to the block's inventory");
        helper.succeed();
    }

    static void mixingTableMenuBindsToBlock(GameTestHelper helper) {
        BlockPos pos = placeMachine(helper, PSBlocks.MIXING_TABLE);
        MixingTableBlockEntity blockEntity = helper.getBlockEntity(pos, MixingTableBlockEntity.class);
        MixingTableScreenHandler menu = clientMenu(helper, PSScreenHandlers.MIXING_TABLE,
                PSScreenHandlers.BlockPosData.STREAM_CODEC, new PSScreenHandlers.BlockPosData(helper.absolutePos(pos)));
        helper.assertTrue(menu.blockEntity == blockEntity, "the mixing table menu has the block entity");
        helper.assertTrue(menu.getSlot(0).container == blockEntity, "the mixing table menu binds to the block's inventory");
        helper.succeed();
    }

    static void barrelMenuBindsToBlock(GameTestHelper helper) {
        fluidMenuBindsToBlock(helper, PSBlocks.OAK_BARREL, BarrelBlockEntity.class, PSScreenHandlers.BARREL);
    }

    static void distilleryMenuBindsToBlock(GameTestHelper helper) {
        fluidMenuBindsToBlock(helper, PSBlocks.DISTILLERY, DistilleryBlockEntity.class, PSScreenHandlers.DISTILLERY);
    }

    static void flaskMenuBindsToBlock(GameTestHelper helper) {
        fluidMenuBindsToBlock(helper, PSBlocks.FLASK, FlaskBlockEntity.class, PSScreenHandlers.FLASK);
    }

    static void mashTubMenuBindsToBlock(GameTestHelper helper) {
        fluidMenuBindsToBlock(helper, PSBlocks.MASH_TUB, MashTubBlockEntity.class, PSScreenHandlers.MASH_TUB);
    }

    private static <B extends FlaskBlockEntity> void fluidMenuBindsToBlock(GameTestHelper helper, Block block, Class<B> blockEntityClass,
            MenuType<FluidContraptionScreenHandler<B>> type) {
        BlockPos pos = placeMachine(helper, block);
        B blockEntity = helper.getBlockEntity(pos, blockEntityClass);
        FluidContraptionScreenHandler<B> menu = clientMenu(helper, type,
                PSScreenHandlers.BlockSideData.STREAM_CODEC, new PSScreenHandlers.BlockSideData(helper.absolutePos(pos), Direction.UP));
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        helper.assertTrue(menu.getBlockEntity() == blockEntity, "the " + name + " menu has the block entity");
        helper.assertTrue(menu.getTank() == blockEntity.getTank(Direction.UP), "the " + name + " menu has the tank of the clicked side");
        helper.assertTrue(menu.getSlot(0).container == blockEntity.ioInventory, "the " + name + " menu binds to the block's inventory");
        helper.succeed();
    }

    /** Places {@code block} on the test origin column and returns its relative position. */
    private static BlockPos placeMachine(GameTestHelper helper, Block block) {
        BlockPos pos = new BlockPos(0, 1, 0);
        helper.setBlock(pos, block);
        return pos;
    }

    /**
     * Builds the menu the way the client does after the server opened it with {@code data}:
     * the data goes through {@code codec} and the loader's client factory.
     */
    // NeoForge deprecates this constructor in favour of its own overload, which common code cannot call.
    @SuppressWarnings("deprecation")
    static <T extends AbstractContainerMenu, D> T clientMenu(GameTestHelper helper, MenuType<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, D> codec, D data) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        codec.encode(buf, data);
        T menu = Services.platform().createClientMenu(type, 1, player.getInventory(), buf);
        helper.assertValueEqual(0, buf.readableBytes(), "bytes left after building the " + BuiltInRegistries.MENU.getKey(type) + " menu");
        return menu;
    }

    /**
     * Item stacks with enchantments (an enchanted book stores them, a sword has them) survive
     * saving and loading a machine, and the block update packet can carry them. Enchantments
     * are registry entries, so the stacks only encode with registry-aware ops.
     */
    static void enchantedItemsInMachinesRoundTrip(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        List<ItemStack> stacks = List.of(enchantedBook(registries), enchantedSword(registries));
        BlockPos pos = new BlockPos(0, 1, 0);
        for (Block block : List.of(PSBlocks.DRYING_TABLE, PSBlocks.MORTAR_PESTLE, PSBlocks.MIXING_TABLE, PSBlocks.FLASK)) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            helper.setBlock(pos, block);
            BlockEntity blockEntity = helper.getBlockEntity(pos, BlockEntity.class);
            Container container = (Container) blockEntity;
            for (int slot = 0; slot < stacks.size(); slot++) {
                container.setItem(slot, stacks.get(slot).copy());
            }

            CompoundTag saved = blockEntity.saveWithFullMetadata(registries);
            BlockEntity loaded = BlockEntity.loadStatic(blockEntity.getBlockPos(), blockEntity.getBlockState(), saved, registries);
            helper.assertTrue(loaded != null, name + " loads from its saved data");
            assertSlots(helper, stacks, (Container) loaded, name + " after save and load");

            CompoundTag update = blockEntity.getUpdateTag(registries);
            BlockEntity client = ((EntityBlock) block).newBlockEntity(blockEntity.getBlockPos(), blockEntity.getBlockState());
            client.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, update));
            assertSlots(helper, stacks, (Container) client, name + " after the update tag");
        }
        helper.succeed();
    }

    /** A paper bag keeps an enchanted stack through saving and through the network codec. */
    static void paperBagKeepsEnchantedContents(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack cookie = new ItemStack(Items.COOKIE);
        cookie.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 1);
        ItemStack bag = new ItemStack(PSItems.PAPER_BAG);
        PaperBagItem.setContents(bag, PaperBagItem.Contents.from(cookie, 5));
        assertBagHolds(helper, cookie, bag, "after filling the bag");

        Tag saved = ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), bag).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved).getOrThrow();
        assertBagHolds(helper, cookie, loaded, "after save and load");

        RegistryFriendlyByteBuf buf = registryBuf(registries);
        ItemStack.STREAM_CODEC.encode(buf, bag);
        assertBagHolds(helper, cookie, ItemStack.STREAM_CODEC.decode(buf), "after the network codec");
        helper.succeed();
    }

    private static void assertBagHolds(GameTestHelper helper, ItemStack expected, ItemStack bag, String when) {
        PaperBagItem.Contents contents = PaperBagItem.getContents(bag);
        helper.assertTrue(ItemStack.isSameItemSameComponents(expected, contents.stack()),
                "the paper bag holds the enchanted cookie " + when + ", got " + contents.stack());
        helper.assertValueEqual(5, contents.count(), "cookies in the paper bag " + when);
    }

    // NeoForge deprecates this constructor in favour of its own overload, which common code cannot call.
    @SuppressWarnings("deprecation")
    private static RegistryFriendlyByteBuf registryBuf(RegistryAccess registries) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
    }

    private static ItemStack enchantedBook(RegistryAccess registries) {
        Holder<Enchantment> efficiency = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
        return EnchantmentHelper.createBook(new EnchantmentInstance(efficiency, 3));
    }

    private static ItemStack enchantedSword(RegistryAccess registries) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 2);
        return sword;
    }

    private static void assertSlots(GameTestHelper helper, List<ItemStack> expected, Container container, String when) {
        for (int slot = 0; slot < expected.size(); slot++) {
            helper.assertTrue(ItemStack.matches(expected.get(slot), container.getItem(slot)),
                    "slot " + slot + " of " + when + " holds " + expected.get(slot) + ", got " + container.getItem(slot));
        }
    }

    /**
     * The four ores drop their material when a pickaxe mines them, as survival needs (they
     * copy coal ore: a pickaxe is the correct tool, and any tier works). A potted morning glory
     * drops the pot and the seeds that were planted in it, like a vanilla potted plant.
     */
    static void oresAndPottedMorningGloryDropItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 1, 0));
        ItemStack pickaxe = new ItemStack(Items.WOODEN_PICKAXE);
        Map<Block, Item> ores = Map.of(
                PSBlocks.SULFUR_ORE, PSItems.SULFUR,
                PSBlocks.PHOSPHORUS_ORE, PSItems.PHOSPHORUS,
                PSBlocks.SALT_DEPOSIT, PSItems.SALT,
                PSBlocks.PYROLUSITE, PSItems.MANGANESE_DIOXIDE);
        ores.forEach((ore, material) -> {
            BlockState state = ore.defaultBlockState();
            String name = BuiltInRegistries.BLOCK.getKey(ore).getPath();
            helper.assertTrue(state.requiresCorrectToolForDrops(), name + " needs the correct tool for drops");
            helper.assertTrue(pickaxe.isCorrectToolForDrops(state), "a wooden pickaxe is the correct tool for " + name);
            List<ItemStack> drops = Block.getDrops(state, level, pos, null, null, pickaxe);
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(material)),
                    name + " mined with a pickaxe drops " + BuiltInRegistries.ITEM.getKey(material) + ", got " + drops);
        });
        List<ItemStack> potDrops = Block.getDrops(PSBlocks.POTTED_MORNING_GLORY.defaultBlockState(), level, pos, null);
        helper.assertTrue(potDrops.stream().anyMatch(stack -> stack.is(Items.FLOWER_POT)), "a potted morning glory drops the pot, got " + potDrops);
        helper.assertTrue(potDrops.stream().anyMatch(stack -> stack.is(PSItems.MORNING_GLORY_SEEDS)),
                "a potted morning glory drops the morning glory seeds, got " + potDrops);
        helper.succeed();
    }

    /**
     * A saved drug influence whose drug type no longer exists (a renamed or removed drug) is
     * dropped when the player loads, and the player ticks without an error. A valid influence in
     * the same list stays.
     */
    static void unknownDrugInfluenceIsDroppedOnLoad(GameTestHelper helper) {
        CompoundTag unknown = new CompoundTag();
        unknown.putString("type", "default");
        unknown.putString("drugType", "orangesunshine:does_not_exist");
        unknown.putDouble("influenceSpeed", 0.5);
        unknown.putDouble("maxInfluence", 1);
        CompoundTag valid = new DrugInfluence(DrugType.LSD, 100, 0.5, 0, 1).toNbt();
        ListTag influences = new ListTag();
        influences.add(unknown);
        influences.add(valid);
        CompoundTag drugState = new CompoundTag();
        drugState.put("drugInfluences", influences);
        CompoundTag playerData = new CompoundTag();
        playerData.put("orangesunshine_drug_properties", drugState);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), playerData));
        DrugProperties properties = DrugProperties.of(player);
        ListTag loaded = properties.toNbt().getListOrEmpty("drugInfluences");
        helper.assertValueEqual(1, loaded.size(), "influences after loading one unknown and one valid influence");
        helper.assertValueEqual(DrugType.LSD.id().toString(), loaded.getCompoundOrEmpty(0).getStringOr("drugType", ""),
                "drug type of the influence that stays");
        try {
            properties.onTick();
        } catch (RuntimeException e) {
            throw helper.assertionException("the drug state tick threw " + e);
        }
        helper.succeed();
    }

    /**
     * The 1.20.1 rift entity type used Fabric's {@code trackRangeBlocks(80)}, which rounds up to 5
     * chunks. {@code EntityType.Builder.clientTrackingRange} takes chunks, and the server tracks an
     * entity for a player up to that many chunks times 16 blocks (capped by the view distance).
     */
    static void entityTrackingRangesMatchOriginal(GameTestHelper helper) {
        helper.assertValueEqual(5, PSEntities.REALITY_RIFT.clientTrackingRange(), "reality_rift tracking range in chunks (80 blocks)");
        helper.succeed();
    }

    /** Every old item id ({@link PSAliases#ITEMS}) and the old iron drying table block id resolve to the canonical entry. */
    static void aliasesResolve(GameTestHelper helper) {
        PSAliases.ITEMS.forEach((from, to) -> helper.assertValueEqual(
                BuiltInRegistries.ITEM.getValue(OrangeSunshine.id(from)), BuiltInRegistries.ITEM.getValue(OrangeSunshine.id(to)), from));
        helper.assertTrue(BuiltInRegistries.BLOCK.getValue(OrangeSunshine.id("iron_drying_table")) == PSBlocks.DRYING_TABLE,
                "iron drying table alias");
        helper.succeed();
    }

    /** An item stack saved under an old item id loads as the canonical item with its count. */
    static void legacyItemStackLoadsAsCanonical(GameTestHelper helper) {
        JsonElement json = JsonParser.parseString("{\"id\":\"orangesunshine:cannabis_buds\",\"count\":5}");
        ItemStack stack = ItemStack.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), json)
                .getOrThrow(message -> helper.assertionException("legacy item stack does not load: " + message));
        helper.assertValueEqual(PSItems.WEED_BUD, stack.getItem(), "item of the legacy stack");
        helper.assertValueEqual(5, stack.getCount(), "count of the legacy stack");
        helper.succeed();
    }

    /** A block state saved under an old block id loads as the canonical block with its properties. */
    static void legacyBlockStateLoadsAsCanonical(GameTestHelper helper) {
        JsonElement json = JsonParser.parseString("{\"Name\":\"orangesunshine:cannabis\",\"Properties\":{\"age\":\"3\"}}");
        BlockState state = BlockState.CODEC.parse(JsonOps.INSTANCE, json)
                .getOrThrow(message -> helper.assertionException("legacy block state does not load: " + message));
        helper.assertValueEqual(PSBlocks.WEED, state.getBlock(), "block of the legacy state");
        helper.assertValueEqual(3, state.getValue(PSBlocks.WEED.getAgeProperty()), "age of the legacy state");
        helper.succeed();
    }

    /** The removed psych tools and armor and the molotov cocktail load as harmless items, and none is registered. */
    static void removedItemsAliasToHarmlessItems(GameTestHelper helper) {
        helper.assertValueEqual(PSItems.PSYCH_INGOT, BuiltInRegistries.ITEM.getValue(OrangeSunshine.id("psych_sword")), "psych_sword");
        helper.assertValueEqual(PSItems.BOTTLE, BuiltInRegistries.ITEM.getValue(OrangeSunshine.id("molotov_cocktail")), "molotov_cocktail");
        PSAliases.ITEMS.forEach((from, to) -> {
            if (to.equals("psych_ingot") || to.equals("bottle")) {
                helper.assertFalse(BuiltInRegistries.ITEM.keySet().contains(OrangeSunshine.id(from)), "removed item " + from + " is registered");
            }
        });
        helper.succeed();
    }

    /**
     * Drug state saved under the R drug id {@code coccaine} (a {@code Drugs} entry and a pending
     * influence) loads as cocaine with its levels, through the interim alias
     * {@link PSAliases#DRUG_TYPES} that Plan 3 Task 3 replaces.
     */
    static void legacyCoccaineDrugStateLoadsAsCocaine(GameTestHelper helper) {
        double desired = 0.6;
        double active = 0.4;
        DrugProperties saved = DrugProperties.of(helper.makeMockPlayer(GameType.SURVIVAL));
        saved.setDrugValue(DrugType.COCAINE, desired);
        ((SimpleDrug) saved.getDrug(DrugType.COCAINE)).setActiveValue(active);
        saved.addToDrug(new DrugInfluence(DrugType.COCAINE, 100, 0.5, 0, 1));
        CompoundTag drugState = saved.toNbt();

        String cocaine = DrugType.COCAINE.id().toString();
        String legacy = OrangeSunshine.id("coccaine").toString();
        CompoundTag drugs = drugState.getCompoundOrEmpty("Drugs");
        drugs.put(legacy, drugs.getCompoundOrEmpty(cocaine));
        drugs.remove(cocaine);
        ListTag influences = drugState.getListOrEmpty("drugInfluences");
        helper.assertValueEqual(1, influences.size(), "saved influences");
        influences.getCompoundOrEmpty(0).putString("drugType", legacy);
        CompoundTag savedDrugs = drugState.getCompoundOrEmpty("Drugs");
        helper.assertTrue(savedDrugs.contains(legacy) && !savedDrugs.contains(cocaine)
                && legacy.equals(drugState.getListOrEmpty("drugInfluences").getCompoundOrEmpty(0).getStringOr("drugType", "")),
                "saved drug state names only the coccaine id");
        CompoundTag playerData = new CompoundTag();
        playerData.put("orangesunshine_drug_properties", drugState);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), playerData));
        DrugProperties loaded = DrugProperties.of(player);
        SimpleDrug drug = (SimpleDrug) loaded.getDrug(DrugType.COCAINE);
        helper.assertValueEqual(desired, drug.getDesiredValue(), "cocaine desired level after loading coccaine");
        helper.assertValueEqual(active, drug.getActiveValue(), "cocaine active level after loading coccaine");
        ListTag loadedInfluences = loaded.toNbt().getListOrEmpty("drugInfluences");
        helper.assertValueEqual(1, loadedInfluences.size(), "influences after loading a coccaine influence");
        helper.assertValueEqual(cocaine, loadedInfluences.getCompoundOrEmpty(0).getStringOr("drugType", ""),
                "drug type of the loaded coccaine influence");
        helper.succeed();
    }

    /**
     * A grid of the recipe's own ingredients (the first item of each, a filled container for a
     * fluid ingredient), or empty if the recipe declares no ingredients.
     */
    static Optional<CraftingInput> ownGrid(CraftingRecipe recipe) {
        if (recipe instanceof ShapedRecipe shaped) {
            return Optional.of(CraftingInput.of(shaped.getWidth(), shaped.getHeight(), shaped.getIngredients().stream()
                    .map(ingredient -> ingredient.map(value -> new ItemStack(firstItem(value))).orElse(ItemStack.EMPTY))
                    .toList()));
        }
        List<ItemStack> stacks = new ArrayList<>();
        if (recipe instanceof FillRecepticalRecipe fill) {
            fill.getIngredients().forEach(ingredient -> stacks.add(new ItemStack(firstItem(ingredient))));
            fill.getReceptical().ifPresent(receptical -> stacks.add(new ItemStack(firstContainer(receptical))));
        } else if (recipe instanceof FluidAwareShapelessRecipe shapeless) {
            shapeless.getFluidAwareIngredients().forEach(ingredient -> stacks.add(stackFor(ingredient)));
        } else if (recipe instanceof ChangeRecepticalRecipe change) {
            change.getIngredients().forEach(ingredient -> stacks.add(new ItemStack(firstItem(ingredient))));
        }
        if (stacks.isEmpty()) {
            return Optional.empty();
        }
        while (stacks.size() < 9) {
            stacks.add(ItemStack.EMPTY);
        }
        return Optional.of(CraftingInput.of(3, 3, stacks));
    }

    private static ItemStack stackFor(OptionalFluidIngredient ingredient) {
        if (ingredient.fluid().isEmpty()) {
            return ingredient.receptical().map(receptical -> new ItemStack(firstItem(receptical))).orElse(ItemStack.EMPTY);
        }
        FluidIngredient fluid = ingredient.fluid().get();
        ItemStack container = new ItemStack(firstContainer(ingredient.receptical().orElseGet(RecipeUtils::fluidContainers), fluid.level()));
        return FluidContainer.of(container).toMutable(container)
                .withFluid(fluid.fluid())
                .withLevel(Integer.MAX_VALUE)
                .withAttributes(fluid.attributes())
                .asStack();
    }

    static Item firstItem(Ingredient ingredient) {
        return items(ingredient).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("an ingredient lists no items"));
    }

    /** The first item of the ingredient that holds fluids, or the first item if none does. */
    private static Item firstContainer(Ingredient ingredient) {
        return firstContainer(ingredient, 0);
    }

    /**
     * The first item of the ingredient that holds at least {@code level} fluid (a recipe that takes
     * a glass bottle of fluid needs more than a shot glass), or the first item if none does.
     */
    private static Item firstContainer(Ingredient ingredient, int level) {
        return items(ingredient).stream()
                .filter(item -> FluidContainer.of(item, null) != null && FluidContainer.of(item, null).getMaxCapacity() >= level)
                .findFirst()
                .orElseGet(() -> firstItem(ingredient));
    }

    @SuppressWarnings("deprecation") // the server has no other way to list the items of an ingredient
    static List<Item> items(Ingredient ingredient) {
        return ingredient.items().map(Holder::value).toList();
    }

    private static boolean isOurs(Identifier id) {
        return id.getNamespace().equals(OrangeSunshine.MOD_ID);
    }

    /** The ids of the mod's data files that {@code lister} finds, sorted. */
    private static List<Identifier> modFiles(MinecraftServer server, FileToIdConverter lister) {
        return lister.listMatchingResources(server.getResourceManager()).keySet().stream()
                .filter(PSGameTests::isOurs)
                .map(lister::fileToId)
                .sorted()
                .toList();
    }
}
