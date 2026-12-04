package moriz.orangesunshine.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;

import io.netty.channel.embedded.EmbeddedChannel;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.fluid.ConsumableFluid;
import moriz.orangesunshine.fluid.DrugFluid;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.item.BongItem;
import moriz.orangesunshine.item.DrinkableItem;
import moriz.orangesunshine.item.EdibleItem;
import moriz.orangesunshine.item.SmokeableItem;
import moriz.orangesunshine.mixin.LootTableAccessor;
import moriz.orangesunshine.platform.NetworkHelper;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.recipe.ChangeRecepticalRecipe;
import moriz.orangesunshine.recipe.FillRecepticalRecipe;
import moriz.orangesunshine.recipe.FluidAwareShapelessRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Data-driven server GameTests over every item, block and recipe of the {@code orangesunshine}
 * namespace (Plan 1b Task 2). New content is covered with no per-item test code. Each test
 * collects one problem per checked thing (an item, a block, a recipe) and fails for every
 * problem that {@link #KNOWN_GAPS} does not list. Registered in {@link PSGameTests#ALL}.
 *
 * <p>The tests place blocks only on the test origin column (x 0, z 0) and the blocks next to
 * it. NeoForge runs every test in the one-block {@code minecraft:empty} structure.
 */
public final class RegistryCoverageTests {
    static final String ITEM_ASSETS = "every_item_has_model_texture_and_name";
    static final String BLOCK_DROPS = "every_block_place_break_drops";
    static final String OBTAINABLE = "every_item_obtainable";
    static final String RECIPES = "every_recipe_craftable";
    static final String CONSUMABLES = "every_consumable_applies_its_substance";

    /** Where the known gaps are described: owner plan, severity and reproduction. */
    static final String FINDINGS = "docs/playtest-findings.md (Registry coverage GameTests)";

    /**
     * Known gaps that a later plan owns, per test: problem key to the finding. Every entry is a
     * finding in {@link #FINDINGS}. The tests fail for every problem not listed here, and for
     * every entry that no longer fails (remove it when Plan 3 fixes it), so the list stays exact.
     */
    static final Map<String, Map<String, String>> KNOWN_GAPS = Map.of(
            ITEM_ASSETS, new Gaps()
                    .add("RC-1: legacy model overrides, ignored since 1.21.4 (filled bong and rig sprites: owner decision pending)",
                            "bong/overrides", "bottle/overrides", "glass_chalice/overrides", "molotov_cocktail/overrides",
                            "morning_glory_lattice/overrides", "obsidian_dust/overrides", "paper_bag/overrides",
                            "peyote_joint/overrides", "rig/overrides", "shot_glass/overrides", "stone_cup/overrides",
                            "wine_grape_lattice/overrides", "wooden_mug/overrides")
                    .build(),
            BLOCK_DROPS, new Gaps()
                    .add("RC-2: no loot table (feature spec 15.9, PSGameTests.BLOCKS_WITHOUT_LOOT_TABLE)",
                            "agave_plant/no_drops", "ayahuasca_block/no_drops", "belladonna/no_drops", "coke_cake/no_drops",
                            "cut_poppy/no_drops", "jimsonweed/no_drops", "juniper_wall_hanging_sign/no_drops", "tomatoes/no_drops")
                    .add("RC-3: coffea loot table drops nothing at age 0", "coffea/no_drops")
                    .add("RC-4: needs the correct tool for drops, but no mineable tag names it",
                            "mortar_pestle/no_drops", "psych_ore/no_drops")
                    .build(),
            OBTAINABLE, new Gaps()
                    .add("RC-5: shears do nothing on agave and nightshade crops (tag c:shears is empty), and the crops have no loot table",
                            "agave_leaf", "belladonna_leaf", "jimsonweed_leaf", "tomato_leaf")
                    .add("RC-6: compound compressor not restored (feature spec section 9)",
                            "ammonia", "codeine", "diethylamine", "ergopeptine_crystals", "ketamine_powder", "lsd25", "mda",
                            "mdma", "pma", "two_cb")
                    .add("RC-6: compound extractor not restored (feature spec section 9)",
                            "ergopeptines", "ergot_alkaloids", "ergotamine", "furosemide", "mescaline", "naloxone", "nic",
                            "salvia_extract", "weed_extract")
                    .add("RC-6: fridge not restored (feature spec section 9)",
                            "bark_solution_4", "dmt", "opium_bottle_1", "opium_bottle_2", "opium_bottle_3")
                    .add("RC-7: cut poppy mechanics not restored (shears on a poppy, glass bottle on a mature cut poppy)",
                            "cut_poppy", "opium_bottle_0")
                    .add("RC-7: shears on a mature San Pedro not implemented, and its loot table never drops it (feature spec 15.2)",
                            "san_pedro_plant")
                    .add("RC-7: ayahuasca vine drop and its loot table are parked (feature spec 15.9)", "ayahuasca_block")
                    .add("RC-7: psych ore world generation not restored (feature spec section 11, 15.15)", "psych_ore")
                    .add("RC-7: juniper hanging sign has no recipe (feature spec section 6: recipe new)", "juniper_hanging_sign")
                    .add("RC-7: drying table recipes for dried shrooms are missing (feature spec 15.10)",
                            "dried_brown_shrooms", "dried_red_shrooms")
                    .build(),
            RECIPES, new Gaps()
                    .add("RC-8: mash table recipe ingredient is an empty c: tag",
                            "fluids/mash_table_with_banana/placement", "fluids/mash_table_with_corn/placement",
                            "fluids/mash_table_with_pineapple/placement", "fluids/mash_table_with_rice/placement")
                    .build(),
            CONSUMABLES, new Gaps()
                    .add("RC-9: cocaine_syringe and morphine_syringe hold only drinkable fluids, which injection refuses (feature spec 15.14)",
                            "cocaine_syringe/no_consumable_fluid", "morphine_syringe/no_consumable_fluid")
                    .add("RC-9: the only syringe fill recipe for cocaine is shadowed by cocaine_syringe (feature spec 15.1)",
                            "cocaine/no_consumer")
                    .build());

    /**
     * Items of {@code every_item_obtainable} whose only survival source is one the test does not
     * simulate, mapped to that source. These are intended, not gaps. The list is exact: the test
     * fails if a simulated source gives one of them.
     */
    static final Map<String, String> SOURCES_OUTSIDE_SIMULATION = Map.of(
            "vomit", "Stomach drops it when a drug makes the player vomit",
            "bag_o_vomit", "Stomach puts it in the off hand when the player vomits while holding a paper bag",
            "fruiting_juniper_leaves", "JuniperLeavesBlock.randomTick turns generated juniper leaves into fruiting leaves, whose loot table drops them with shears",
            "morning_glory_lattice", "feature spec section 6: creative-only crop state of the lattice (exempt)",
            "wine_grape_lattice", "feature spec section 6: creative-only crop state of the lattice (exempt)");

    /**
     * Mod {@code blocks/*} loot tables that no block owns but code rolls, mapped to that code.
     * {@code every_item_obtainable} does not count them as loot: their items count only when the
     * block use simulation runs that code. The list is exact.
     */
    static final Map<String, String> CODE_ROLLED_LOOT_TABLES = Map.of(
            "blocks/morning_glory_lattice_farming", "BurdenedLatticeBlock.useItemOn rolls <table>_farming when shears cut a grown, non-persistent lattice",
            "blocks/wine_grape_lattice_farming", "BurdenedLatticeBlock.useItemOn rolls <table>_farming when shears cut a grown, non-persistent lattice");

    /** Builds one test's known gaps: problem key to finding. A key may appear only once. */
    private static final class Gaps {
        private final Map<String, String> gaps = new TreeMap<>();

        Gaps add(String finding, String... keys) {
            for (String key : keys) {
                if (gaps.put(key, finding) != null) {
                    throw new IllegalStateException("known gap listed twice: " + key);
                }
            }
            return this;
        }

        Map<String, String> build() {
            return Collections.unmodifiableMap(gaps);
        }
    }

    /** Breaks per block until it drops something: a leaf block drops nothing about 93 times in 100. */
    static final int MAX_BREAKS = 256;

    /** Ticks per drug influence update ({@code DrugProperties.onTick} updates every 5th tick). */
    private static final int TICKS_PER_INFLUENCE_UPDATE = 5;

    /** The block a test places, on the origin column. */
    private static final BlockPos TARGET = new BlockPos(0, 2, 0);

    /**
     * Where the block placement test puts a support block and which of its faces the player
     * clicks: below (farmland for crops, dirt for plants, stone for the rest, sand for cacti),
     * then a stone wall (wall signs) and a stone ceiling (hanging signs). Each one places at
     * {@link #TARGET}.
     */
    private static final List<Support> SUPPORTS = List.of(
            new Support(TARGET.below(), Direction.UP, Blocks.FARMLAND),
            new Support(TARGET.below(), Direction.UP, Blocks.DIRT),
            new Support(TARGET.below(), Direction.UP, Blocks.STONE),
            new Support(TARGET.below(), Direction.UP, Blocks.SAND),
            new Support(TARGET.south(), Direction.NORTH, Blocks.STONE),
            new Support(TARGET.above(), Direction.DOWN, Blocks.STONE));

    /** The diamond tool for each vanilla mineable tag. */
    private static final List<Pair<TagKey<Block>, Item>> TOOLS = List.of(
            Pair.of(BlockTags.MINEABLE_WITH_PICKAXE, Items.DIAMOND_PICKAXE),
            Pair.of(BlockTags.MINEABLE_WITH_AXE, Items.DIAMOND_AXE),
            Pair.of(BlockTags.MINEABLE_WITH_SHOVEL, Items.DIAMOND_SHOVEL),
            Pair.of(BlockTags.MINEABLE_WITH_HOE, Items.DIAMOND_HOE));

    private record Support(BlockPos pos, Direction face, Block block) {
    }

    private RegistryCoverageTests() {
    }

    // ------------------------------------------------------------------------------------------
    // every_item_has_model_texture_and_name
    // ------------------------------------------------------------------------------------------

    /**
     * Every item has a name, an item model definition, and the models and textures that the
     * definition names, read from the mod jar through {@code PlatformHelper.openModResource}:
     * <ul>
     *   <li>{@code lang}: {@code en_us.json} has the item's description id
     *       ({@code item.orangesunshine.<id>}, or {@code block.orangesunshine.<id>} for an item
     *       that uses its block's name), the key the game shows.</li>
     *   <li>{@code item_model}: {@code assets/orangesunshine/items/<id>.json} exists and names a model.</li>
     *   <li>{@code model}: each mod model it names, and their parents, exist.</li>
     *   <li>{@code texture}: each mod texture of those models exists.</li>
     *   <li>{@code overrides}: since 1.21.4 the game ignores the {@code overrides} of a model, so a
     *       model that only an override names never shows unless the definition selects it.</li>
     * </ul>
     * Vanilla models and textures (such as {@code item/generated}) are not in the mod jar and are
     * not checked.
     */
    static void everyItemHasModelTextureAndName(GameTestHelper helper) {
        KnownGapReport.start();
        Map<String, String> problems = new TreeMap<>();
        JsonObject lang = readModJson("assets/orangesunshine/lang/en_us.json")
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::getAsJsonObject)
                .orElseThrow(() -> helper.assertionException("the mod has no assets/orangesunshine/lang/en_us.json"));
        for (Item item : modItems()) {
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (!lang.has(item.getDescriptionId())) {
                problems.put(id + "/lang", "en_us.json has no " + item.getDescriptionId());
            }
            String definitionPath = "assets/orangesunshine/items/" + id + ".json";
            Optional<JsonElement> definition = readModJson(definitionPath);
            if (definition.isEmpty()) {
                problems.put(id + "/item_model", "no item model definition " + definitionPath);
                continue;
            }
            Set<Identifier> selected = new LinkedHashSet<>();
            collectDefinitionModels(definition.get(), selected);
            if (selected.isEmpty()) {
                problems.put(id + "/item_model", definitionPath + " names no model");
                continue;
            }
            Set<Identifier> missingModels = new TreeSet<>();
            Set<Identifier> missingTextures = new TreeSet<>();
            Set<Identifier> overrides = new TreeSet<>();
            Set<Identifier> visited = new HashSet<>();
            for (Identifier model : selected) {
                checkModel(model, visited, missingModels, missingTextures, overrides);
            }
            overrides.removeAll(selected);
            if (!missingModels.isEmpty()) {
                problems.put(id + "/model", "missing models " + missingModels);
            }
            if (!missingTextures.isEmpty()) {
                problems.put(id + "/texture", "missing textures " + missingTextures);
            }
            if (!overrides.isEmpty()) {
                problems.put(id + "/overrides", "legacy model overrides name " + overrides
                        + ", which the item definition never selects, so they never show");
            }
        }
        finish(helper, ITEM_ASSETS, problems);
    }

    /** Models that an item definition selects: {@code minecraft:model} nodes and the base of {@code minecraft:special}. */
    private static void collectDefinitionModels(JsonElement node, Set<Identifier> out) {
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            String type = object.has("type") && object.get("type").isJsonPrimitive()
                    ? stripMinecraft(object.get("type").getAsString()) : "";
            if (type.equals("model") && object.has("model")) {
                out.add(Identifier.parse(object.get("model").getAsString()));
            } else if (type.equals("special") && object.has("base")) {
                out.add(Identifier.parse(object.get("base").getAsString()));
            }
            object.entrySet().forEach(entry -> collectDefinitionModels(entry.getValue(), out));
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectDefinitionModels(element, out));
        }
    }

    private static void checkModel(Identifier model, Set<Identifier> visited, Set<Identifier> missingModels,
            Set<Identifier> missingTextures, Set<Identifier> overrides) {
        if (!isOurs(model) || !visited.add(model)) {
            return;
        }
        Optional<JsonElement> json = readModJson("assets/" + model.getNamespace() + "/models/" + model.getPath() + ".json");
        if (json.isEmpty() || !json.get().isJsonObject()) {
            missingModels.add(model);
            return;
        }
        JsonObject object = json.get().getAsJsonObject();
        if (object.has("parent")) {
            checkModel(Identifier.parse(object.get("parent").getAsString()), visited, missingModels, missingTextures, overrides);
        }
        if (object.has("textures") && object.get("textures").isJsonObject()) {
            for (Map.Entry<String, JsonElement> texture : object.getAsJsonObject("textures").entrySet()) {
                JsonElement value = texture.getValue();
                String sprite = value.isJsonObject() && value.getAsJsonObject().has("sprite")
                        ? value.getAsJsonObject().get("sprite").getAsString()
                        : value.isJsonPrimitive() ? value.getAsString() : "#";
                if (sprite.startsWith("#")) {
                    continue;
                }
                Identifier textureId = Identifier.parse(sprite);
                if (isOurs(textureId) && !modResourceExists("assets/" + textureId.getNamespace() + "/textures/" + textureId.getPath() + ".png")) {
                    missingTextures.add(textureId);
                }
            }
        }
        if (object.has("overrides") && object.get("overrides").isJsonArray()) {
            for (JsonElement override : object.getAsJsonArray("overrides")) {
                if (override.isJsonObject() && override.getAsJsonObject().has("model")) {
                    Identifier overrideModel = Identifier.parse(override.getAsJsonObject().get("model").getAsString());
                    overrides.add(overrideModel);
                    checkModel(overrideModel, visited, missingModels, missingTextures, overrides);
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // every_block_place_break_drops
    // ------------------------------------------------------------------------------------------

    /**
     * Every block with an item form is placed by its item and broken in survival, and drops what
     * its loot table can drop:
     * <ol>
     *   <li>A mock server player places the block with its item on a support from
     *       {@link #SUPPORTS}, the first one where the block appears.</li>
     *   <li>The player breaks it through {@code ServerPlayerGameMode.destroyBlock}, the survival
     *       path, holding the correct tool: the diamond tool of the block's vanilla mineable tag
     *       if the block needs the correct tool for drops, else an empty hand.</li>
     *   <li>The drops must hold at least one item, each of them one that the block's loot table
     *       (with nested tables) can drop. A table with a {@code minecraft:dynamic} entry may also
     *       drop the block's own item (the block adds it with its contents). A table whose drops
     *       depend on chance is broken up to {@link #MAX_BREAKS} times.</li>
     * </ol>
     * Problem keys are {@code <block>/place}, {@code /no_drops}, {@code /unexpected_drop} and
     * {@code /threw}, so a known gap of one check does not hide a new problem of another.
     */
    static void everyBlockPlaceBreakDrops(GameTestHelper helper) {
        KnownGapReport.start();
        ServerLevel level = helper.getLevel();
        Map<String, String> problems = new TreeMap<>();
        LootWalker loot = new LootWalker(level.getServer());
        try (MockServerPlayer mock = MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            for (Block block : blocksByLightBlock()) {
                Item item = block.asItem();
                if (item == Items.AIR) {
                    continue;
                }
                String id = BuiltInRegistries.BLOCK.getKey(block).getPath();
                try {
                    checkPlaceBreakDrops(helper, player, loot, block, item)
                            .ifPresent(problem -> problems.put(id + "/" + problem.kind(), problem.problem()));
                } catch (RuntimeException e) {
                    problems.put(id + "/threw", e.toString());
                } finally {
                    clearArea(helper);
                }
            }
        }
        finish(helper, BLOCK_DROPS, problems);
    }

    /**
     * The mod's blocks, those that let the most light through first. The server computes light on
     * another thread, so a block that was at {@link #TARGET} can leave it dark for the next
     * placement until that thread catches up. A crop needs light 8 to be placed, so every crop
     * comes before the first block that dims {@link #TARGET}.
     */
    private static List<Block> blocksByLightBlock() {
        List<Block> blocks = new ArrayList<>(modBlocks());
        blocks.sort(Comparator.comparingInt(block -> block.defaultBlockState().getLightBlock()));
        return blocks;
    }

    /** The problem of one block, keyed {@code place}, {@code no_drops} or {@code unexpected_drop}, or empty. */
    private static Optional<Outcome> checkPlaceBreakDrops(GameTestHelper helper, ServerPlayer player, LootWalker loot, Block block, Item item) {
        Optional<Support> support = SUPPORTS.stream().filter(candidate -> place(helper, player, block, item, candidate)).findFirst();
        if (support.isEmpty()) {
            return Optional.of(new Outcome("place", "its item " + BuiltInRegistries.ITEM.getKey(item) + " places no " + BuiltInRegistries.BLOCK.getKey(block)
                    + " on farmland, dirt, stone or sand, against a stone wall or under a stone ceiling"));
        }
        ResourceKey<LootTable> tableKey = block.getLootTable().orElse(null);
        LootItems possible = tableKey == null ? LootItems.NONE : loot.items(tableKey);
        Set<Item> allowed = new HashSet<>(possible.items());
        if (possible.dynamic()) {
            allowed.add(item);
        }
        BlockState placed = helper.getLevel().getBlockState(helper.absolutePos(TARGET));
        ItemStack tool = toolFor(placed);
        // A table that cannot drop anything (or no table) drops nothing on every break.
        int breaks = allowed.isEmpty() ? 1 : MAX_BREAKS;
        List<ItemStack> drops = List.of();
        for (int attempt = 0; attempt < breaks && drops.isEmpty(); attempt++) {
            if (attempt > 0 && !place(helper, player, block, item, support.get())) {
                return Optional.of(new Outcome("place", "placing it again on " + BuiltInRegistries.BLOCK.getKey(support.get().block()) + " failed"));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
            player.gameMode.destroyBlock(helper.absolutePos(TARGET));
            drops = collectDrops(helper);
        }
        String toolName = tool.isEmpty() ? "an empty hand" : BuiltInRegistries.ITEM.getKey(tool.getItem()).toString();
        if (drops.isEmpty()) {
            StringBuilder problem = new StringBuilder("drops nothing when broken with ").append(toolName)
                    .append(" (").append(breaks).append(breaks == 1 ? " break)" : " breaks)");
            if (tableKey == null || !loot.exists(tableKey)) {
                problem.append(": it has no loot table");
            } else if (allowed.isEmpty()) {
                problem.append(": its loot table ").append(tableKey.identifier()).append(" names no item");
            }
            if (placed.requiresCorrectToolForDrops() && tool.isEmpty()) {
                problem.append(": it needs the correct tool for drops, but no vanilla mineable tag names it");
            }
            return Optional.of(new Outcome("no_drops", problem.toString()));
        }
        List<String> unexpected = drops.stream()
                .filter(stack -> !allowed.contains(stack.getItem()))
                .map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                .distinct()
                .toList();
        if (!unexpected.isEmpty()) {
            return Optional.of(new Outcome("unexpected_drop", "dropped " + unexpected + ", which its loot table "
                    + (tableKey == null ? "(none)" : tableKey.identifier()) + " cannot drop"));
        }
        return Optional.empty();
    }

    /** Places {@code block} at {@link #TARGET} with {@code item} on {@code support} and reports whether the block is there. */
    private static boolean place(GameTestHelper helper, ServerPlayer player, Block block, Item item, Support support) {
        clearArea(helper);
        helper.setBlock(support.pos(), support.block());
        BlockPos supportPos = helper.absolutePos(support.pos());
        Vec3 hit = Vec3.atCenterOf(supportPos).relative(support.face(), 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(hit, support.face(), supportPos, false)));
        return helper.getLevel().getBlockState(helper.absolutePos(TARGET)).is(block);
    }

    /** The correct tool for {@code state}: the diamond tool of its mineable tag, or an empty hand if it needs none or no tag names it. */
    private static ItemStack toolFor(BlockState state) {
        if (!state.requiresCorrectToolForDrops()) {
            return ItemStack.EMPTY;
        }
        return TOOLS.stream()
                .filter(tool -> state.is(tool.getFirst()))
                .map(tool -> new ItemStack(tool.getSecond()))
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------------------------------
    // every_item_obtainable
    // ------------------------------------------------------------------------------------------

    /**
     * Every item of the mod has a survival source (Review Focus 1). The obtainable items are the
     * union of:
     * <ul>
     *   <li>recipe outputs: the item stacks ({@code id}) in the {@code result} (vanilla and most
     *       mod types) or {@code output} (mortar and pestle, mixing table) of every loaded recipe,
     *       not a {@code fluid} result, and what each crafting recipe of the mod assembles from
     *       its own ingredients;</li>
     *   <li>loot: every {@code minecraft} and {@code orangesunshine} loot table with the tables
     *       it nests, read from its pools ({@link LootTableAccessor}). The mod's
     *       {@code chests/*} tables count only when a walked table nests them: no code adds
     *       them to a vanilla chest (feature spec bug 15.8). A {@code blocks/*} table counts only
     *       when a registered block owns it. Problem {@code loot <table>/orphan} reports one
     *       that no block owns, unless {@link #CODE_ROLLED_LOOT_TABLES} lists it. A block's own
     *       loot table does not make the block's own item obtainable (the player needs the item
     *       to place the block), unless world generation places the block;</li>
     *   <li>villager and wandering trader trades (vanilla treasure maps are skipped: they search
     *       the world for a structure and sell only maps);</li>
     *   <li>block use: every mod block without a block entity, at every age, used with an empty
     *       hand, shears, bone meal, a diamond axe and a glass bottle, and every vanilla small
     *       flower used with shears. The items it pops count (harvesting, such as the agave leaf),
     *       its own item only if world generation places it. A block that the use turns into
     *       another mod block (stripping a log) counts with every item of that block's loot
     *       table;</li>
     *   <li>world generation (the blocks that a mod configured feature or structure template
     *       places) gives no item itself. The player breaks or harvests the block, so it lets the
     *       block's loot table and harvest give the block's own item;</li>
     *   <li>fluid containers: the filled form of every fluid container for every mod fluid.</li>
     * </ul>
     * Sources are not chained: an item counts when a recipe gives it, even if an input of that
     * recipe has no source. {@link #SOURCES_OUTSIDE_SIMULATION} lists the items whose only
     * source is one that the test does not simulate.
     */
    static void everyItemObtainable(GameTestHelper helper) {
        KnownGapReport.start();
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Set<Item> obtainable = new HashSet<>();
        Map<String, String> problems = new TreeMap<>();

        addRecipeOutputs(level, obtainable, problems);
        Set<Block> worldgen = worldgenBlocks(server, problems);
        OrangeSunshine.LOGGER.info("[{}] world generation places {} mod blocks: {}", OBTAINABLE, worldgen.size(),
                worldgen.stream().map(block -> BuiltInRegistries.BLOCK.getKey(block).getPath()).sorted().toList());
        addLootOutputs(server, worldgen, obtainable, problems);
        addTradeOutputs(helper, obtainable, problems);
        addHarvestOutputs(helper, new LootWalker(server), worldgen, obtainable);
        addFilledContainers(obtainable);

        for (Item item : modItems()) {
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            boolean outside = SOURCES_OUTSIDE_SIMULATION.containsKey(id);
            if (!obtainable.contains(item) && !outside) {
                problems.put(id, "no recipe, loot table, trade, block use or fluid container gives it");
            } else if (obtainable.contains(item) && outside) {
                problems.put(id, "listed in SOURCES_OUTSIDE_SIMULATION, but a simulated source gives it now: remove it");
            }
        }
        new TreeSet<>(SOURCES_OUTSIDE_SIMULATION.keySet()).stream()
                .filter(id -> item(OrangeSunshine.MOD_ID + ":" + id).isEmpty())
                .forEach(id -> problems.put(id, "listed in SOURCES_OUTSIDE_SIMULATION, but no such item is registered"));
        finish(helper, OBTAINABLE, problems);
    }

    private static void addRecipeOutputs(ServerLevel level, Set<Item> out, Map<String, String> problems) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            try {
                JsonElement json = Recipe.CODEC.encodeStart(ops, recipe).getOrThrow();
                if (json.isJsonObject()) {
                    for (String key : List.of("result", "output")) {
                        if (json.getAsJsonObject().has(key)) {
                            collectItemIds(json.getAsJsonObject().get(key), out);
                        }
                    }
                }
            } catch (RuntimeException e) {
                if (isOurs(holder.id().identifier())) {
                    problems.put("recipe " + holder.id().identifier().getPath(), "its result cannot be read: " + e);
                }
            }
            if (isOurs(holder.id().identifier()) && recipe instanceof CraftingRecipe crafting && crafting.getType() == RecipeType.CRAFTING) {
                try {
                    grid(crafting).map(input -> crafting.assemble(input, level.registryAccess()))
                            .filter(stack -> !stack.isEmpty())
                            .ifPresent(stack -> out.add(stack.getItem()));
                } catch (RuntimeException e) {
                    // every_recipe_craftable reports the recipe.
                }
            }
        }
    }

    /**
     * Item ids under {@code id} keys (the item stack codec) in a recipe result or output. A
     * {@code fluid} subtree is skipped: a fluid id can equal an item id (the tomato fluid and item).
     */
    private static void collectItemIds(JsonElement node, Set<Item> out) {
        if (node.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : node.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("id") && entry.getValue().isJsonPrimitive()) {
                    item(entry.getValue().getAsString()).ifPresent(out::add);
                } else if (!entry.getKey().equals("fluid")) {
                    collectItemIds(entry.getValue(), out);
                }
            }
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectItemIds(element, out));
        }
    }

    private static void addLootOutputs(MinecraftServer server, Set<Block> worldgen, Set<Item> out, Map<String, String> problems) {
        LootWalker loot = new LootWalker(server);
        Map<ResourceKey<LootTable>, Block> owners = new HashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            block.getLootTable().ifPresent(key -> owners.putIfAbsent(key, block));
        }
        Set<String> rolledByCode = new TreeSet<>(CODE_ROLLED_LOOT_TABLES.keySet());
        server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE).listElementIds()
                .filter(key -> key.identifier().getNamespace().equals("minecraft")
                        || isOurs(key.identifier()) && !key.identifier().getPath().startsWith("chests/"))
                .forEach(key -> {
                    Block owner = owners.get(key);
                    String path = key.identifier().getPath();
                    if (path.startsWith("blocks/") && owner == null) {
                        boolean listed = isOurs(key.identifier()) && rolledByCode.remove(path);
                        if (!listed) {
                            problems.put("loot " + key.identifier() + "/orphan",
                                    "no registered block owns this blocks/ loot table, so nothing rolls it");
                        }
                        return;
                    }
                    Set<Item> items = new HashSet<>(loot.items(key).items());
                    if (owner != null && !worldgen.contains(owner)) {
                        items.remove(owner.asItem());
                    }
                    out.addAll(items);
                });
        rolledByCode.forEach(path -> problems.put("loot " + OrangeSunshine.MOD_ID + ":" + path + "/orphan",
                "listed in CODE_ROLLED_LOOT_TABLES, but it is not an unowned blocks/ table: remove it"));
    }

    private static void addTradeOutputs(GameTestHelper helper, Set<Item> out, Map<String, String> problems) {
        ServerLevel level = helper.getLevel();
        Villager trader = EntityType.VILLAGER.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (trader == null) {
            throw helper.assertionException("cannot create a villager to read the trades");
        }
        trader.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(TARGET)));
        List<VillagerTrades.ItemListing> listings = new ArrayList<>();
        VillagerTrades.TRADES.values().forEach(levels -> levels.values().forEach(array -> listings.addAll(List.of(array))));
        VillagerTrades.WANDERING_TRADER_TRADES.forEach(pair -> listings.addAll(List.of(pair.getLeft())));
        for (VillagerTrades.ItemListing listing : listings) {
            // Vanilla keeps this class package-private. A treasure map searches the world for a
            // structure (slow, loads chunks) and sells only a map.
            if (listing.getClass().getSimpleName().equals("TreasureMapForEmeralds")) {
                continue;
            }
            try {
                MerchantOffer offer = listing.getOffer(level, trader, level.getRandom());
                if (offer != null) {
                    out.add(offer.getResult().getItem());
                }
            } catch (RuntimeException e) {
                problems.put("trade " + listing.getClass().getName(), "threw " + e);
            }
        }
        trader.discard();
    }

    /**
     * Uses every mod block without a block entity, at every age, with each tool, and every
     * vanilla small flower with shears (the cut poppy mechanic of feature spec section 6).
     */
    private static void addHarvestOutputs(GameTestHelper helper, LootWalker loot, Set<Block> worldgen, Set<Item> out) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<ItemStack> tools = List.of(ItemStack.EMPTY, new ItemStack(Items.SHEARS), new ItemStack(Items.BONE_MEAL),
                new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.GLASS_BOTTLE));
        for (Block block : modBlocks()) {
            if (block instanceof EntityBlock) {
                continue;
            }
            for (BlockState state : harvestStates(block)) {
                for (ItemStack tool : tools) {
                    useBlock(helper, player, loot, worldgen, state, tool, out);
                }
            }
        }
        BuiltInRegistries.BLOCK.getTagOrEmpty(BlockTags.SMALL_FLOWERS).forEach(flower ->
                useBlock(helper, player, loot, worldgen, flower.value().defaultBlockState(), new ItemStack(Items.SHEARS), out));
        clearArea(helper);
    }

    private static void useBlock(GameTestHelper helper, Player player, LootWalker loot, Set<Block> worldgen, BlockState state,
            ItemStack tool, Set<Item> out) {
        clearArea(helper);
        helper.setBlock(TARGET.below(), Blocks.FARMLAND);
        helper.setBlock(TARGET, state);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
        try {
            helper.useBlock(TARGET, player);
        } catch (RuntimeException e) {
            // A block that cannot be used this way gives nothing.
        }
        collectDrops(helper).stream()
                .map(ItemStack::getItem)
                .filter(item -> item != state.getBlock().asItem() || worldgen.contains(state.getBlock()))
                .forEach(out::add);
        Block after = helper.getBlockState(TARGET).getBlock();
        if (after != state.getBlock() && isOurs(BuiltInRegistries.BLOCK.getKey(after))) {
            after.getLootTable().ifPresent(key -> out.addAll(loot.items(key).items()));
        }
    }

    /** The default state and the default state at every value of an {@code age} property. */
    private static List<BlockState> harvestStates(Block block) {
        List<BlockState> states = new ArrayList<>();
        BlockState base = block.defaultBlockState();
        states.add(base);
        for (Property<?> property : base.getProperties()) {
            if (property instanceof IntegerProperty age && property.getName().equals("age")) {
                for (int value : age.getPossibleValues()) {
                    states.add(base.setValue(age, value));
                }
            }
        }
        return states;
    }

    /** Mod blocks that a mod configured feature or structure template places (block state {@code Name}, tilled patch {@code block}). */
    private static Set<Block> worldgenBlocks(MinecraftServer server, Map<String, String> problems) {
        Set<Block> blocks = new HashSet<>();
        RegistryOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        server.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).listElements()
                .filter(feature -> isOurs(feature.key().identifier()))
                .forEach(feature -> {
                    try {
                        collectStateNames(ConfiguredFeature.DIRECT_CODEC.encodeStart(ops, feature.value()).getOrThrow(), blocks);
                    } catch (RuntimeException e) {
                        problems.put("configured feature " + feature.key().identifier().getPath(), "cannot be read: " + e);
                    }
                });
        server.getStructureManager().listTemplates().filter(RegistryCoverageTests::isOurs).forEach(id ->
                server.getStructureManager().get(id).ifPresent(template -> collectPaletteBlocks(template, blocks)));
        blocks.removeIf(block -> !isOurs(BuiltInRegistries.BLOCK.getKey(block)));
        return blocks;
    }

    private static void collectStateNames(JsonElement node, Set<Block> out) {
        if (node.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : node.getAsJsonObject().entrySet()) {
                // "Name" of a block state, or "block" of the mod's tilled patch feature.
                if ((entry.getKey().equals("Name") || entry.getKey().equals("block")) && entry.getValue().isJsonPrimitive()) {
                    block(entry.getValue().getAsString()).ifPresent(out::add);
                } else {
                    collectStateNames(entry.getValue(), out);
                }
            }
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectStateNames(element, out));
        }
    }

    private static void collectPaletteBlocks(StructureTemplate template, Set<Block> out) {
        CompoundTag saved = template.save(new CompoundTag());
        List<ListTag> palettes = new ArrayList<>();
        palettes.add(saved.getListOrEmpty("palette"));
        for (Tag palette : saved.getListOrEmpty("palettes")) {
            if (palette instanceof ListTag list) {
                palettes.add(list);
            }
        }
        for (ListTag palette : palettes) {
            for (Tag state : palette) {
                if (state instanceof CompoundTag compound) {
                    block(compound.getStringOr("Name", "")).ifPresent(out::add);
                }
            }
        }
    }

    /** The filled form of every fluid container (vanilla or mod) for every mod fluid it can hold. */
    private static void addFilledContainers(Set<Item> out) {
        for (Item item : BuiltInRegistries.ITEM) {
            FluidContainer container = FluidContainer.of(item, null);
            if (container == null) {
                continue;
            }
            for (SimpleFluid fluid : SimpleFluid.all()) {
                if (!fluid.isEmpty() && fluid.isSuitableContainer(container)) {
                    out.add(container.asFilled(fluid));
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // every_recipe_craftable
    // ------------------------------------------------------------------------------------------

    /**
     * Every recipe of the mod can be made:
     * <ul>
     *   <li>{@code placement}: each ingredient of every recipe (any type, special recipes
     *       excepted) matches at least one item. The recipe manager logs "can't be placed due to
     *       empty ingredients" for the others.</li>
     *   <li>{@code grid}: every crafting recipe matches a grid built from the first item of each
     *       ingredient (a filled container for a fluid ingredient), and {@code assemble} gives the
     *       declared result: the item and count of its recipe display, or the fluid of a fill
     *       recipe in its receptical.</li>
     * </ul>
     * {@code PSGameTests#CRAFTING_RECIPES_WITHOUT_OWN_GRID} lists the crafting recipes that
     * declare no ingredients.
     */
    static void everyRecipeCraftable(GameTestHelper helper) {
        KnownGapReport.start();
        ServerLevel level = helper.getLevel();
        Map<String, String> problems = new TreeMap<>();
        int crafting = 0;
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            Identifier id = holder.id().identifier();
            if (!isOurs(id)) {
                continue;
            }
            Recipe<?> recipe = holder.value();
            if (!recipe.isSpecial() && recipe.placementInfo().isImpossibleToPlace()) {
                problems.put(id.getPath() + "/placement", "an ingredient of this " + BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())
                        + " recipe matches no item");
            }
            if (recipe instanceof CraftingRecipe craftingRecipe && recipe.getType() == RecipeType.CRAFTING
                    && !PSGameTests.CRAFTING_RECIPES_WITHOUT_OWN_GRID.containsKey(id.getPath())) {
                crafting++;
                try {
                    checkGrid(level, craftingRecipe).ifPresent(problem -> problems.put(id.getPath() + "/grid", problem));
                } catch (RuntimeException e) {
                    problems.put(id.getPath() + "/grid", "threw " + e);
                }
            }
        }
        helper.assertTrue(crafting > 0, "no orangesunshine crafting recipes loaded");
        finish(helper, RECIPES, problems);
    }

    private static Optional<String> checkGrid(ServerLevel level, CraftingRecipe recipe) {
        Optional<CraftingInput> grid = grid(recipe);
        if (grid.isEmpty()) {
            return Optional.of("no grid can be built from its ingredients");
        }
        CraftingInput input = grid.get();
        if (!recipe.matches(input, level)) {
            return Optional.of("does not match the grid of its own ingredients " + input.items());
        }
        ItemStack result = recipe.assemble(input, level.registryAccess());
        if (result.isEmpty()) {
            return Optional.of("assembled an empty stack from " + input.items());
        }
        if (recipe instanceof FillRecepticalRecipe fill) {
            SimpleFluid fluid = FluidContainer.of(result).getFluid(result);
            if (fluid != fill.getOutputFluid().fluid()) {
                return Optional.of("assembled " + result + " holding " + fluid.getId() + ", declared " + fill.getOutputFluid().fluid().getId());
            }
            return Optional.empty();
        }
        List<RecipeDisplay> displays = recipe.display();
        if (displays.isEmpty()) {
            return Optional.empty();
        }
        ItemStack declared = displays.get(0).result().resolveForFirstStack(SlotDisplayContext.fromLevel(level));
        if (!declared.isEmpty() && (declared.getItem() != result.getItem() || declared.getCount() != result.getCount())) {
            return Optional.of("assembled " + result + ", declared " + declared);
        }
        return Optional.empty();
    }

    /**
     * A 3x3 (or the shaped size) grid of the first item of each ingredient, or empty if the
     * recipe declares no ingredients. The mod's own crafting serializers use
     * {@link PSGameTests#ownGrid}.
     */
    static Optional<CraftingInput> grid(CraftingRecipe recipe) {
        if (recipe instanceof ShapedRecipe || recipe instanceof FillRecepticalRecipe
                || recipe instanceof FluidAwareShapelessRecipe || recipe instanceof ChangeRecepticalRecipe) {
            return PSGameTests.ownGrid(recipe);
        }
        if (recipe instanceof ShapelessRecipe shapeless) {
            List<ItemStack> stacks = new ArrayList<>();
            for (Ingredient ingredient : shapeless.placementInfo().ingredients()) {
                stacks.add(new ItemStack(PSGameTests.firstItem(ingredient)));
            }
            if (stacks.isEmpty()) {
                return Optional.empty();
            }
            while (stacks.size() < 9) {
                stacks.add(ItemStack.EMPTY);
            }
            return Optional.of(CraftingInput.of(3, 3, stacks));
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------------------------------
    // every_consumable_applies_its_substance
    // ------------------------------------------------------------------------------------------

    /**
     * Every item whose use applies a drug raises that drug for the player who uses it, and every
     * drug fluid has a container that consumes it. The expected drugs come from the code: the
     * influence of an {@link EdibleItem}, the influences of a {@link SmokeableItem}, each
     * consumable of a {@link BongItem} (held in the off hand), and the per-liter influences of
     * each {@link DrugFluid} in a {@link DrinkableItem} (cups, bottles, syringes), in each variant
     * the fluid offers ({@code getDefaultStacks}, one variant per set of drugs).
     *
     * <p>A container holds a fluid when the fluid calls it suitable
     * ({@code SimpleFluid.isSuitableContainer}) or when a crafting fill recipe that the recipe
     * manager returns for its own grid puts the fluid into it (its receptical ingredient). The expected answer of {@code use} comes from the fluid
     * settings and the container's consumption type: a drinking container accepts a drinkable
     * fluid, an injecting container accepts an injectable fluid, and it refuses the others. An
     * item whose use ends on release (the molotov cocktail is thrown) is not a consumable.
     *
     * <p>A mock server player (joined through {@code PlayerList.placeNewPlayer}, survival,
     * hungry) uses the item through {@code ItemStack.use}, then {@code ItemStack.finishUsingItem}
     * runs, and the drug state ticks until every expected drug level is above 0, for at most the
     * longest influence delay. Problem keys:
     * <ul>
     *   <li>{@code <case>/refused}, {@code <case>/accepted}: {@code use} did not give the expected answer;</li>
     *   <li>{@code <case>/no_effect}, {@code <case>/died}, {@code <case>/threw}: an accepted use did not raise its drugs;</li>
     *   <li>{@code <fluid>/no_consumer}: no container that holds the drug fluid consumes it and raises its drugs;</li>
     *   <li>{@code <container>/no_consumable_fluid}: the container consumes none of the fluids it holds.</li>
     * </ul>
     */
    static void everyConsumableAppliesItsSubstance(GameTestHelper helper) {
        KnownGapReport.start();
        Map<String, String> problems = new TreeMap<>();
        Map<SimpleFluid, Set<Item>> filled = fillRecipeContainers(helper.getLevel());
        List<Consumption> cases = new ArrayList<>();
        for (Item item : modItems()) {
            consumptions(item, filled, cases::add);
        }
        helper.assertTrue(!cases.isEmpty(), "no item of the mod applies a drug");
        Set<String> effective = new HashSet<>();
        int effects = 0;
        int refusedAsExpected = 0;
        try (MockServerPlayer mock = MockServerPlayer.join(helper)) {
            for (Consumption consumption : cases) {
                try {
                    Outcome outcome = consume(helper, mock.player(), consumption);
                    if (outcome.problem() != null) {
                        problems.put(consumption.name() + "/" + outcome.kind(), outcome.problem());
                    } else if (outcome.kind().equals("effect")) {
                        effects++;
                        if (consumption.fluid() != null) {
                            effective.add("fluid " + consumption.fluid());
                            effective.add("container " + consumption.container());
                        }
                    } else {
                        refusedAsExpected++;
                    }
                } catch (RuntimeException e) {
                    problems.put(consumption.name() + "/threw", e.toString());
                }
            }
        }
        Set<String> drugFluids = drugFluidsWithInfluence();
        for (String fluid : drugFluids) {
            if (!effective.contains("fluid " + fluid)) {
                problems.put(fluid + "/no_consumer",
                        "no container that holds it (suitable or by a fill recipe) consumes it and raises its drugs");
            }
        }
        for (Consumption consumption : cases) {
            if (consumption.container() != null && !effective.contains("container " + consumption.container())) {
                problems.put(consumption.container() + "/no_consumable_fluid",
                        "it consumes none of the drug fluids it holds (suitable or by a fill recipe)");
            }
        }
        OrangeSunshine.LOGGER.info("[{}] {} cases, {} raised their drugs, {} refused as the fluid settings expect, {} drug fluids checked",
                CONSUMABLES, cases.size(), effects, refusedAsExpected, drugFluids.size());
        finish(helper, CONSUMABLES, problems);
    }

    /**
     * One use of an item: the stack in the main hand, the stack in the off hand, the influences
     * that its code declares, and whether {@code use} must accept it. For a container case,
     * {@code fluid} and {@code container} name the drug fluid and the container (else null).
     */
    private record Consumption(String name, ItemStack stack, ItemStack offhand, List<DrugInfluence> influences,
            boolean accepts, @Nullable String fluid, @Nullable String container) {
        static Consumption item(String name, ItemStack stack, ItemStack offhand, List<DrugInfluence> influences) {
            return new Consumption(name, stack, offhand, influences, true, null, null);
        }
    }

    /** The result of one use: {@code effect}, {@code refused_as_expected}, or a problem of kind {@code kind}. */
    private record Outcome(String kind, @Nullable String problem) {
        static Outcome ok(String kind) {
            return new Outcome(kind, null);
        }
    }

    /** The ids of the drug fluids that raise a drug in at least one of their variants, sorted. */
    private static Set<String> drugFluidsWithInfluence() {
        Set<String> fluids = new TreeSet<>();
        for (SimpleFluid fluid : SimpleFluid.all()) {
            if (fluid instanceof DrugFluid drug) {
                fluid.getDefaultStacks(FluidContainer.UNLIMITED, stack -> drug.getDrugInfluencesPerLiter(stack, influence -> {
                    if (influence.getMaxInfluence() > 0) {
                        fluids.add(fluid.getId().getPath());
                    }
                }));
            }
        }
        return fluids;
    }

    /**
     * The containers that a crafting fill recipe of the mod fills with each fluid (its receptical
     * ingredient). A recipe counts only when the recipe manager returns it for its own grid: a
     * shadowed recipe ({@code PSGameTests.SHADOWED_CRAFTING_RECIPES}) never runs in survival.
     */
    private static Map<SimpleFluid, Set<Item>> fillRecipeContainers(ServerLevel level) {
        Map<SimpleFluid, Set<Item>> filled = new HashMap<>();
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            if (isOurs(holder.id().identifier()) && holder.value() instanceof FillRecepticalRecipe fill
                    && fill.getType() == RecipeType.CRAFTING && reachable(level, holder, fill)) {
                fill.getReceptical().ifPresent(receptical -> filled
                        .computeIfAbsent(fill.getOutputFluid().fluid(), fluid -> new HashSet<>())
                        .addAll(PSGameTests.items(receptical)));
            }
        }
        return filled;
    }

    private static boolean reachable(ServerLevel level, RecipeHolder<?> holder, CraftingRecipe recipe) {
        return PSGameTests.ownGrid(recipe)
                .flatMap(grid -> level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level))
                .filter(found -> found.id().equals(holder.id()))
                .isPresent();
    }

    private static void consumptions(Item item, Map<SimpleFluid, Set<Item>> filled, Consumer<Consumption> out) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        if (item instanceof EdibleItem edible) {
            out.accept(Consumption.item(id, new ItemStack(item), ItemStack.EMPTY, List.of(edible.getDrugInfluence())));
        } else if (item instanceof SmokeableItem smokeable) {
            out.accept(Consumption.item(id, new ItemStack(item), ItemStack.EMPTY, smokeable.getDrugInfluences()));
        } else if (item instanceof BongItem bong) {
            for (BongItem.Consumable consumable : bong.consumables) {
                ItemStack consumed = consumable.consumedItem().copy();
                out.accept(Consumption.item(id + " with " + BuiltInRegistries.ITEM.getKey(consumed.getItem()).getPath(),
                        new ItemStack(item), consumed, consumable.drugInfluences().apply(consumed)));
            }
        } else if (item instanceof DrinkableItem container
                // An item whose use ends on release (the molotov cocktail) throws its fluid
                // instead of drinking it.
                && !item.useOnRelease(new ItemStack(item))) {
            ConsumableFluid.ConsumptionType type = container.getConsumptionType();
            for (SimpleFluid fluid : SimpleFluid.all()) {
                if (!(fluid instanceof DrugFluid drug)
                        || !fluid.isSuitableContainer(container) && !filled.getOrDefault(fluid, Set.of()).contains(item)) {
                    continue;
                }
                boolean accepts = type == ConsumableFluid.ConsumptionType.DRINK ? drug.isDrinkable() : drug.isInjectable();
                String fluidId = fluid.getId().getPath();
                Set<Set<DrugType>> seen = new HashSet<>();
                fluid.getDefaultStacks(container, stack -> {
                    List<DrugInfluence> influences = new ArrayList<>();
                    drug.getDrugInfluencesPerLiter(stack, influence -> {
                        if (influence.getMaxInfluence() > 0) {
                            influences.add(influence);
                        }
                    });
                    if (!influences.isEmpty() && seen.add(drugTypes(influences))) {
                        out.accept(new Consumption(id + " of " + fluidId + " " + drugNames(influences),
                                stack, ItemStack.EMPTY, influences, accepts, fluidId, id));
                    }
                });
            }
        }
    }

    private static Outcome consume(GameTestHelper helper, ServerPlayer player, Consumption consumption) {
        ServerLevel level = helper.getLevel();
        DrugProperties.of(player).copyFrom(new DrugProperties(player), true);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(0);
        player.stopUsingItem();
        player.setItemInHand(InteractionHand.OFF_HAND, consumption.offhand().copy());
        player.setItemInHand(InteractionHand.MAIN_HAND, consumption.stack().copy());

        InteractionResult result = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
        if (!result.consumesAction()) {
            return consumption.accepts()
                    ? new Outcome("refused", "use() returned " + result + ", expected the player to start using it")
                    : Outcome.ok("refused_as_expected");
        }
        if (!consumption.accepts()) {
            player.stopUsingItem();
            return new Outcome("accepted", "use() returned " + result
                    + ", expected a refusal: the container's consumption type does not match the fluid settings");
        }
        player.getMainHandItem().finishUsingItem(level, player);
        player.stopUsingItem();

        DrugProperties properties = DrugProperties.of(player);
        Set<DrugType> pending = drugTypes(consumption.influences());
        int maxDelay = consumption.influences().stream().mapToInt(DrugInfluence::getDelay).max().orElse(0);
        int ticks = (maxDelay + 2) * TICKS_PER_INFLUENCE_UPDATE;
        for (int tick = 0; tick < ticks && !pending.isEmpty() && player.isAlive(); tick++) {
            player.tickCount++;
            properties.onTick();
            pending.removeIf(type -> properties.getDrugValue(type) > 0);
        }
        if (!player.isAlive()) {
            return new Outcome("died", "the player died while the drugs took effect");
        }
        if (!pending.isEmpty()) {
            return new Outcome("no_effect", "the drug level stayed 0 for "
                    + pending.stream().map(type -> type.id().getPath()).sorted().toList() + " for " + ticks + " ticks after use");
        }
        return Outcome.ok("effect");
    }

    private static Set<DrugType> drugTypes(Collection<DrugInfluence> influences) {
        return influences.stream().map(DrugInfluence::getDrugType).collect(Collectors.toCollection(HashSet::new));
    }

    private static List<String> drugNames(Collection<DrugInfluence> influences) {
        return influences.stream().map(influence -> influence.getDrugType().id().getPath()).distinct().sorted().toList();
    }

    // ------------------------------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------------------------------

    /**
     * Fails for every problem that {@link #KNOWN_GAPS} does not list for {@code test}, and for
     * every listed gap that no longer fails. Logs and records the known gaps that still fail
     * ({@link KnownGapReport}).
     */
    private static void finish(GameTestHelper helper, String test, Map<String, String> problems) {
        Map<String, String> gaps = KNOWN_GAPS.getOrDefault(test, Map.of());
        List<String> unexpected = new ArrayList<>();
        Map<String, String> known = new TreeMap<>();
        problems.forEach((key, problem) -> {
            if (gaps.containsKey(key)) {
                known.put(key, problem);
            } else {
                unexpected.add(key + ": " + problem);
            }
        });
        new TreeSet<>(gaps.keySet()).stream()
                .filter(key -> !problems.containsKey(key))
                .forEach(key -> unexpected.add(key + ": listed in KNOWN_GAPS but passes now, remove it"));
        known.forEach((key, problem) -> OrangeSunshine.LOGGER.info("[{}] known gap {}: {} ({})", test, key, problem, gaps.get(key)));
        KnownGapReport.record(test, known);
        helper.assertTrue(unexpected.isEmpty(), unexpected.size() + " problems not in KNOWN_GAPS (" + FINDINGS + "): "
                + String.join("; ", unexpected));
        helper.succeed();
    }

    /**
     * A mock server player that joined through {@code PlayerList.placeNewPlayer}, in survival, so
     * advancements and stats work as for a real player. While it is in the game,
     * {@link RecordingNetworkHelper} records the mod's payloads instead of sending them: the mock
     * connection has no client, and NeoForge refuses a payload on a connection that did not
     * negotiate the channel. {@link #close} removes the player and restores the network helper.
     */
    private record MockServerPlayer(ServerPlayer player, NetworkHelper network, EmbeddedChannel channel) implements AutoCloseable {
        static MockServerPlayer join(GameTestHelper helper) {
            MinecraftServer server = helper.getLevel().getServer();
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
            ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
            NetworkHelper network = Services.network();
            Services.overrideForTest(NetworkHelper.class, new RecordingNetworkHelper(network));
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            EmbeddedChannel channel = new EmbeddedChannel(connection);
            try {
                server.getPlayerList().placeNewPlayer(connection, player, cookie);
                player.setGameMode(GameType.SURVIVAL);
            } catch (RuntimeException e) {
                channel.close();
                Services.overrideForTest(NetworkHelper.class, network);
                throw e;
            }
            return new MockServerPlayer(player, network, channel);
        }

        @Override
        public void close() {
            try {
                player.level().getServer().getPlayerList().remove(player);
            } finally {
                channel.close();
                Services.overrideForTest(NetworkHelper.class, network);
            }
        }
    }

    /** The items and experience dropped around the origin column, which are then removed. */
    private static List<ItemStack> collectDrops(GameTestHelper helper) {
        AABB area = new AABB(helper.absolutePos(TARGET)).inflate(1);
        List<ItemStack> drops = new ArrayList<>();
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
            drops.add(entity.getItem().copy());
            entity.discard();
        }
        helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, area).forEach(Entity::discard);
        return drops;
    }

    /** Clears the 3x4x3 blocks around {@link #TARGET} from the top down (a plant goes before its support) and its drops. */
    private static void clearArea(GameTestHelper helper) {
        for (int y = 4; y >= 1; y--) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!helper.getBlockState(pos).isAir()) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                }
            }
        }
        collectDrops(helper);
    }

    /** The mod's items, sorted by id. */
    private static List<Item> modItems() {
        return BuiltInRegistries.ITEM.stream()
                .filter(item -> isOurs(BuiltInRegistries.ITEM.getKey(item)))
                .sorted((a, b) -> BuiltInRegistries.ITEM.getKey(a).compareTo(BuiltInRegistries.ITEM.getKey(b)))
                .toList();
    }

    /** The mod's blocks, sorted by id. */
    private static List<Block> modBlocks() {
        return BuiltInRegistries.BLOCK.stream()
                .filter(block -> isOurs(BuiltInRegistries.BLOCK.getKey(block)))
                .sorted((a, b) -> BuiltInRegistries.BLOCK.getKey(a).compareTo(BuiltInRegistries.BLOCK.getKey(b)))
                .toList();
    }

    private static Optional<Item> item(String id) {
        Identifier parsed = Identifier.tryParse(id);
        return parsed == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(parsed).filter(item -> item != Items.AIR);
    }

    private static Optional<Block> block(String id) {
        Identifier parsed = Identifier.tryParse(id);
        return parsed == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(parsed).filter(block -> block != Blocks.AIR);
    }

    private static boolean isOurs(Identifier id) {
        return id.getNamespace().equals(OrangeSunshine.MOD_ID);
    }

    private static String stripMinecraft(String id) {
        return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
    }

    private static boolean modResourceExists(String path) {
        Optional<InputStream> stream = Services.platform().openModResource(path);
        stream.ifPresent(RegistryCoverageTests::closeQuietly);
        return stream.isPresent();
    }

    /** Parses a JSON file of the mod jar. A file that is not valid JSON counts as missing. */
    private static Optional<JsonElement> readModJson(String path) {
        Optional<InputStream> stream = Services.platform().openModResource(path);
        if (stream.isEmpty()) {
            return Optional.empty();
        }
        try (Reader reader = new InputStreamReader(stream.get(), StandardCharsets.UTF_8)) {
            return Optional.of(JsonParser.parseReader(reader));
        } catch (JsonParseException e) {
            OrangeSunshine.LOGGER.warn("{} is not valid JSON: {}", path, e.getMessage());
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void closeQuietly(InputStream stream) {
        try {
            stream.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The items a loot table can drop and whether it has a {@code minecraft:dynamic} entry. */
    private record LootItems(Set<Item> items, boolean dynamic) {
        static final LootItems NONE = new LootItems(Set.of(), false);
    }

    /**
     * Reads loot tables through their pools ({@link LootTableAccessor}) encoded as JSON:
     * {@code minecraft:item} entries, the items of {@code minecraft:tag} entries, and the
     * tables that {@code minecraft:loot_table} entries nest, by key or inline.
     */
    private static final class LootWalker {
        private final ReloadableServerRegistries.Holder tables;
        private final RegistryOps<JsonElement> ops;
        private final Map<ResourceKey<LootTable>, LootItems> cache = new HashMap<>();

        LootWalker(MinecraftServer server) {
            this.tables = server.reloadableRegistries();
            this.ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        }

        boolean exists(ResourceKey<LootTable> key) {
            return tables.getLootTable(key) != LootTable.EMPTY;
        }

        LootItems items(ResourceKey<LootTable> key) {
            LootItems cached = cache.get(key);
            if (cached != null) {
                return cached;
            }
            cache.put(key, LootItems.NONE); // a table that nests itself stops here
            Set<Item> items = new HashSet<>();
            boolean[] dynamic = {false};
            LootTable table = tables.getLootTable(key);
            if (table != LootTable.EMPTY) {
                for (LootPool pool : ((LootTableAccessor) table).orangesunshine$getPools()) {
                    walk(LootPool.CODEC.encodeStart(ops, pool).getOrThrow(), items, dynamic);
                }
            }
            LootItems result = new LootItems(Set.copyOf(items), dynamic[0]);
            cache.put(key, result);
            return result;
        }

        private void walk(JsonElement node, Set<Item> items, boolean[] dynamic) {
            if (node.isJsonArray()) {
                node.getAsJsonArray().forEach(element -> walk(element, items, dynamic));
                return;
            }
            if (!node.isJsonObject()) {
                return;
            }
            JsonObject object = node.getAsJsonObject();
            String type = object.has("type") && object.get("type").isJsonPrimitive() ? stripMinecraft(object.get("type").getAsString()) : "";
            switch (type) {
                case "item" -> item(object.get("name").getAsString()).ifPresent(items::add);
                case "tag" -> BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, Identifier.parse(object.get("name").getAsString())))
                        .forEach(holder -> items.add(holder.value()));
                case "dynamic" -> dynamic[0] = true;
                case "loot_table" -> {
                    JsonElement value = object.get("value");
                    if (value != null && value.isJsonPrimitive()) {
                        LootItems nested = items(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(value.getAsString())));
                        items.addAll(nested.items());
                        dynamic[0] |= nested.dynamic();
                    }
                }
                default -> {
                }
            }
            object.entrySet().forEach(entry -> walk(entry.getValue(), items, dynamic));
        }
    }

    /**
     * Records each failing item of a known gap in {@code <dir>/server/results.json}, suite
     * {@code server-<loader>-known-gaps}, where {@code <dir>} is the system property
     * {@code orangesunshine.playtest.dir} ({@code <loader>/build/playtest}, set by the GameTest
     * runs). {@code dev-tools/playtest/report.py} counts them as skipped and lists them under
     * "Known gaps". The pass and fail counts of the server suite come from the GameTest JUnit
     * report (suite {@code server-<loader>}). Without the property it writes nothing.
     */
    static final class KnownGapReport {
        private static final Map<String, Map<String, String>> RECORDED = new TreeMap<>();
        private static boolean started;

        private KnownGapReport() {
        }

        /**
         * Deletes the file of an earlier run, once per JVM. Each registry test calls it first, so
         * a run that stops before any registry test finishes leaves no stale known gaps.
         */
        static synchronized void start() {
            if (started) {
                return;
            }
            started = true;
            Optional<Path> file = file();
            if (file.isPresent()) {
                try {
                    Files.deleteIfExists(file.get());
                } catch (IOException e) {
                    throw new UncheckedIOException("cannot delete " + file.get(), e);
                }
            }
        }

        private static Optional<Path> file() {
            String dir = System.getProperty("orangesunshine.playtest.dir");
            return dir == null || dir.isBlank() ? Optional.empty() : Optional.of(Path.of(dir, "server", "results.json"));
        }

        static synchronized void record(String test, Map<String, String> known) {
            start();
            Optional<Path> target = file();
            if (target.isEmpty()) {
                return;
            }
            RECORDED.put(test, Map.copyOf(known));
            JsonArray skips = new JsonArray();
            RECORDED.forEach((name, gaps) -> new TreeMap<>(gaps).forEach((key, problem) -> {
                JsonObject skip = new JsonObject();
                skip.addProperty("test", name + " / " + key);
                skip.addProperty("message", problem + " [" + KNOWN_GAPS.get(name).get(key) + "]");
                skips.add(skip);
            }));
            JsonObject results = new JsonObject();
            results.addProperty("suite", "server-" + Services.platform().loaderName().toLowerCase(Locale.ROOT) + "-known-gaps");
            results.addProperty("passed", 0);
            results.addProperty("failed", 0);
            results.addProperty("skipped", skips.size());
            results.add("failures", new JsonArray());
            results.add("skips", skips);
            Path file = target.get();
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, results + "\n", StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException("cannot write " + file, e);
            }
        }
    }
}
