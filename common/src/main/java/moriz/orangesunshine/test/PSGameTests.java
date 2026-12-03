package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameRules;
import moriz.orangesunshine.PSGameplay;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.PSWoodTypes;
import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.fluid.ChemicalExtractFluid;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.item.PSItems;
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
import moriz.orangesunshine.world.gen.ModPlacedFeatures;
import moriz.orangesunshine.world.gen.PSWorldGen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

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

    /** The LSD dose (desired value) the drug state tests apply. */
    private static final double LSD_DOSE = 0.75;
    /** The LSD level (active value) the save and load test applies. */
    private static final double LSD_ACTIVE = 0.5;
    /** Brain ticks the addict test waits. Vanilla ResetProfession runs on every brain tick. */
    private static final int ADDICT_CHECK_DELAY_TICKS = 10;

    /**
     * Recipe files in {@code data/orangesunshine/recipe} after the 1.21.11 data migration
     * ({@code dev-tools/migrate_data_1_21_11.py} prints it). Every one of them must load.
     */
    static final int EXPECTED_RECIPE_COUNT = 158;

    /**
     * Blocks with an item form that have no loot table file yet, so they drop nothing. The data
     * migration adds no drops; Plan 3 decides them and removes each entry here (the test fails if
     * an entry gets a loot table, so the list stays exact).
     */
    static final Set<String> BLOCKS_WITHOUT_LOOT_TABLE = Set.of(
            "agave_plant", "ayahuasca_block", "belladonna", "coke_cake", "cut_poppy", "jimsonweed",
            "juniper_wall_hanging_sign", "tomatoes");

    /**
     * Crafting recipes of the mod's own serializers that no grid can be built for from their
     * declared ingredients, with the reason. The list is exact: the test fails if an entry gets a
     * grid or another recipe has none.
     */
    static final Map<String, String> CRAFTING_RECIPES_WITHOUT_OWN_GRID = Map.of(
            "fluids/pour_drink", "declares no ingredients: it pours between any two fluid containers");

    /**
     * Crafting recipes whose own grid an earlier recipe also matches, mapped to that recipe, so
     * the recipe manager returns the other one. The original data pack has
     * {@code fluids/holder_with_cocaine} (fill recipe) and {@code cocaine_syringe} (vanilla
     * shapeless) with the same three inputs: syringe, water bucket and cocaine powder. The data
     * migration keeps both; Plan 3 decides which one stays. The list is exact, like
     * {@link #CRAFTING_RECIPES_WITHOUT_OWN_GRID}.
     */
    static final Map<String, String> SHADOWED_CRAFTING_RECIPES = Map.of(
            "fluids/holder_with_cocaine", "cocaine_syringe");

    /**
     * Mod fluids that {@code data/minecraft/tags/fluid/water.json} (from the original data pack)
     * does not list. On Fabric vanilla treats only tagged fluids as water, so entities ignore these
     * three. NeoForge gives every mod fluid a water-like fluid type, so entities swim in them. A
     * later plan decides whether the tag gets them. The list is exact, like
     * {@link #BLOCKS_WITHOUT_LOOT_TABLE}.
     */
    static final Set<String> FLUIDS_OUTSIDE_WATER_TAG = Set.of("agave", "kava", "bath_salts");

    /** A test: {@code name} is its snake-case id path (the test id is {@code orangesunshine:<name>} on NeoForge). */
    public record Entry(String name, Consumer<GameTestHelper> test) {
    }

    public static final List<Entry> ALL = List.of(
            new Entry("smoke_mod_loaded", PSGameTests::smokeModLoaded),
            new Entry("drug_payload_codec_round_trip", PSGameTests::drugPayloadCodecRoundTrip),
            new Entry("drug_properties_save_load_round_trip", PSGameTests::drugPropertiesSaveLoadRoundTrip),
            new Entry("sync_on_join_sends_full_state", PSGameTests::syncOnJoinSendsFullState),
            new Entry("drug_state_survives_respawn", PSGameTests::drugStateSurvivesRespawn),
            new Entry("all_recipes_load", PSGameTests::allRecipesLoad),
            new Entry("all_loot_tables_load", PSGameTests::allLootTablesLoad),
            new Entry("all_advancements_load", PSGameTests::allAdvancementsLoad),
            new Entry("all_structure_templates_load", PSGameTests::allStructureTemplatesLoad),
            new Entry("crafting_dirt_grid_matches_nothing", PSGameTests::craftingDirtGridMatchesNothing),
            new Entry("custom_crafting_recipes_match_own_inputs", PSGameTests::customCraftingRecipesMatchOwnInputs),
            new Entry("lsa_blotter_matches_distilled_fluid", PSGameTests::lsaBlotterMatchesDistilledFluid),
            new Entry("sleep_deprivation_game_rule_registered", PSGameTests::sleepDeprivationGameRuleRegistered),
            new Entry("juniper_signs_have_block_entities", PSGameTests::juniperSignsHaveBlockEntities),
            new Entry("drug_dealer_poi_matches_drying_tables", PSGameTests::drugDealerPoiMatchesDryingTables),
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
            new Entry("entity_in_mod_fluid_behaves_like_water", PSGameTests::entityInModFluidBehavesLikeWater));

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
     * the client receives it. A respawn after death starts without drugs. The mock player joins
     * through {@code PlayerList.placeNewPlayer} like {@link #syncOnJoinSendsFullState}, and
     * {@link RecordingNetworkHelper} records the sends.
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

            ServerPlayer respawned = players.respawn(leftEnd, false, Entity.RemovalReason.KILLED);
            current = respawned;
            helper.assertValueEqual(0.0, lsdDose(respawned), "LSD dose after respawning from death");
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
     * Every loot table file of the mod loads, and every block of the mod that has a loot table
     * and an item form has a loaded (not empty) loot table, except {@link #BLOCKS_WITHOUT_LOOT_TABLE}.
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
            if (registries.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id)) == LootTable.EMPTY) {
                problems.add("loot table " + id + " did not load");
            }
        }
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
            if (!isOurs(blockId) || block.asItem() == Items.AIR) {
                continue;
            }
            block.getLootTable().ifPresent(key -> {
                boolean loaded = registries.getLootTable(key) != LootTable.EMPTY;
                boolean known = BLOCKS_WITHOUT_LOOT_TABLE.contains(blockId.getPath());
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

    /** Every drying table state maps to the drug dealer POI type (the loader POI API maps the states). */
    static void drugDealerPoiMatchesDryingTables(GameTestHelper helper) {
        for (Block block : List.of(PSBlocks.DRYING_TABLE, PSBlocks.IRON_DRYING_TABLE)) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                Optional<Holder<PoiType>> poi = PoiTypes.forState(state);
                helper.assertTrue(poi.isPresent() && poi.get().is(PSTradeOffers.DRUG_DEALER_POI),
                        state + " maps to the drug dealer POI, got " + poi.map(Holder::getRegisteredName).orElse("none"));
            }
        }
        helper.succeed();
    }

    /**
     * A drug addict has no job site, and vanilla {@code ResetProfession} would make it jobless on the
     * next brain tick. The ResetProfession mixin keeps the profession on both loaders.
     */
    static void drugAddictKeepsProfessionWithoutJobSite(GameTestHelper helper) {
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(1, 2, 1));
        villager.setVillagerData(villager.getVillagerData()
                .withProfession(helper.getLevel().registryAccess(), PSTradeOffers.DRUG_ADDICT_PROFESSION));
        villager.refreshBrain(helper.getLevel());
        helper.runAfterDelay(ADDICT_CHECK_DELAY_TICKS, () -> {
            helper.assertTrue(villager.getVillagerData().profession().is(PSTradeOffers.DRUG_ADDICT_PROFESSION),
                    "villager is still a drug addict, got " + villager.getVillagerData().profession().getRegisteredName());
            helper.succeed();
        });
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
     * A grid of the recipe's own ingredients (the first item of each, a filled container for a
     * fluid ingredient), or empty if the recipe declares no ingredients.
     */
    private static Optional<CraftingInput> ownGrid(CraftingRecipe recipe) {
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
        if (ingredient.receptical().isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (ingredient.fluid().isEmpty()) {
            return new ItemStack(firstItem(ingredient.receptical().get()));
        }
        FluidIngredient fluid = ingredient.fluid().get();
        ItemStack container = new ItemStack(firstContainer(ingredient.receptical().get()));
        return FluidContainer.of(container).toMutable(container)
                .withFluid(fluid.fluid())
                .withLevel(Integer.MAX_VALUE)
                .withAttributes(fluid.attributes())
                .asStack();
    }

    private static Item firstItem(Ingredient ingredient) {
        return items(ingredient).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("an ingredient lists no items"));
    }

    /** The first item of the ingredient that holds fluids, or the first item if none does. */
    private static Item firstContainer(Ingredient ingredient) {
        return items(ingredient).stream()
                .filter(item -> FluidContainer.of(item, null) != null)
                .findFirst()
                .orElseGet(() -> firstItem(ingredient));
    }

    @SuppressWarnings("deprecation") // the server has no other way to list the items of an ingredient
    private static List<Item> items(Ingredient ingredient) {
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
