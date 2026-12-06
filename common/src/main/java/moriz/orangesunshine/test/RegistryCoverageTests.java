package moriz.orangesunshine.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;

import io.netty.channel.embedded.EmbeddedChannel;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.entity.RealityRiftEntity;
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
import moriz.orangesunshine.recipe.FluidIngredient;
import moriz.orangesunshine.recipe.MashingRecipe;
import moriz.orangesunshine.recipe.SmeltingFluidRecipe;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.DoseSource;
import moriz.orangesunshine.substance.SecondaryLookup;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceRoute;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.effect.GameOnlyEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.BlockItem;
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
     * every entry that no longer fails, so the list stays exact. Plan 3 Task 17 emptied it.
     */
    static final Map<String, Map<String, String>> KNOWN_GAPS = Map.of();

    /**
     * Items of {@code every_item_obtainable} whose only survival source is one the test does not
     * simulate, mapped to that source. These are intended, not gaps. The list is exact: the test
     * fails if a simulated source gives one of them. Remove an entry only in a change that adds a
     * simulation of its source.
     */
    static final Map<String, String> SOURCES_OUTSIDE_SIMULATION = Map.of(
            "vomit", "Stomach drops it when a drug makes the player vomit",
            "bag_o_vomit", "Stomach puts it in the off hand when the player vomits while holding a paper bag",
            "fruiting_juniper_leaves", "JuniperLeavesBlock.randomTick turns generated juniper leaves into fruiting leaves, whose loot table drops them with shears",
            "morning_glory_lattice", "feature spec section 6: creative-only crop state of the lattice (exempt)",
            "wine_grape_lattice", "feature spec section 6: creative-only crop state of the lattice (exempt)");

    /**
     * Mash tub recipes whose only ingredient is a {@code c:} convention tag that the mod leaves
     * empty, mapped to that tag (RC-8, closed by Plan 3 Task 17 as compat by design). No vanilla or
     * mod item is a banana, corn, pineapple or rice: a crop mod fills the tag, and the recipe
     * works then. {@code every_recipe_craftable} accepts that such a recipe cannot be placed only
     * while its tag is empty, and {@code every_item_obtainable} accepts that its fluid has no
     * source only then. The list is exact: a listed recipe must load and use the tag.
     */
    static final Map<String, String> COMPAT_TAG_RECIPES = Map.of(
            "fluids/mash_table_with_banana", "c:bananas",
            "fluids/mash_table_with_corn", "c:corn",
            "fluids/mash_table_with_pineapple", "c:pineapples",
            "fluids/mash_table_with_rice", "c:rice");

    /**
     * Mod {@code blocks/*} loot tables that no block owns but code rolls, mapped to that code.
     * {@code every_item_obtainable} does not count them as loot: their items count only when the
     * block use simulation runs that code. The list is exact.
     */
    static final Map<String, String> CODE_ROLLED_LOOT_TABLES = Map.of(
            "blocks/morning_glory_lattice_farming", "BurdenedLatticeBlock.useItemOn rolls <table>_farming when shears cut a grown, non-persistent lattice",
            "blocks/wine_grape_lattice_farming", "BurdenedLatticeBlock.useItemOn rolls <table>_farming when shears cut a grown, non-persistent lattice");

    /** Breaks per block until it drops something: a leaf block drops nothing about 93 times in 100. */
    static final int MAX_BREAKS = 256;

    /** Ticks per drug influence update ({@code DrugProperties.onTick} updates every 5th tick). */
    private static final int TICKS_PER_INFLUENCE_UPDATE = 5;

    /** The block a test places, on the origin column. */
    static final BlockPos TARGET = new BlockPos(0, 2, 0);

    /**
     * Where the block placement test puts a support block and which of its faces the player
     * clicks: below (farmland for crops, dirt for plants, stone for the rest, sand for cacti,
     * podzol for mushrooms in daylight),
     * then a stone wall (wall signs) and a stone ceiling (hanging signs). Each one places at
     * {@link #TARGET}.
     */
    private static final List<Support> SUPPORTS = List.of(
            new Support(TARGET.below(), Direction.UP, Blocks.FARMLAND),
            new Support(TARGET.below(), Direction.UP, Blocks.DIRT),
            new Support(TARGET.below(), Direction.UP, Blocks.STONE),
            new Support(TARGET.below(), Direction.UP, Blocks.SAND),
            new Support(TARGET.below(), Direction.UP, Blocks.PODZOL),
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
        KnownGaps.start();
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
        KnownGaps.start();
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
                    + " on farmland, dirt, stone, sand or podzol, against a stone wall or under a stone ceiling"));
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
     * Every item of the mod can be obtained in survival through a chain of obtainable inputs
     * (Review Focus 1, Plan 3 Task 17 fixed point). The test collects sources, each with the
     * items, fluids and placed blocks it needs and the items, fluids and placed blocks it gives.
     * Every item outside the {@code orangesunshine} namespace counts as obtainable from the
     * start. Then it fires every source whose needs are met, until no source fires any more. The
     * sources:
     * <ul>
     *   <li>recipes: the item ingredients of every loaded recipe ({@code placementInfo}), the
     *       fluids it names outside its result, the machine of its recipe type
     *       ({@link #RECIPE_TYPE_MACHINES}), and the distillery and a flask for a fluid that must be
     *       distilled. It gives the item stacks ({@code id}) and fluids of its {@code result} or
     *       {@code output}, and what each crafting recipe of the mod assembles from its own
     *       ingredients. A recipe that cannot be placed (an ingredient matches no item) never
     *       fires;</li>
     *   <li>loot: every {@code minecraft} and {@code orangesunshine} loot table with the tables
     *       it nests, read from its pools ({@link LootTableAccessor}). The mod's
     *       {@code chests/*} tables count only when a walked table nests them. A {@code blocks/*}
     *       table of a mod block needs that block placed: world generation places it, its own item
     *       is obtainable, or a block use turns another block into it. Problem
     *       {@code loot <table>/orphan} reports a {@code blocks/*} table that no block owns,
     *       unless {@link #CODE_ROLLED_LOOT_TABLES} lists it;</li>
     *   <li>villager and wandering trader trades: they need only the items the trade costs, not
     *       the profession's job site block or the trader (vanilla treasure maps are skipped:
     *       they search the world for a structure and sell only maps);</li>
     *   <li>block use: every mod block without a block entity, at every age, used with an empty
     *       hand, shears, bone meal, a diamond axe and a glass bottle, and every vanilla small
     *       flower used with shears. It needs the block placed and gives what the use pops or puts
     *       into the inventory. A block that the use turns into another mod block (stripping a log,
     *       cutting a poppy) counts as placed, with every item of its loot table;</li>
     *   <li>a reality rift that finishes closing ({@code riftSaltDropChance} set to 1 for the
     *       simulation, as {@code SyntheticChainTests#closingRiftDropsSalt}): it needs a
     *       {@code rift_jar}. Rifts spawn by random tick ({@code randomTicksUntilRiftSpawn}) at
     *       size 0 to 1, but a rift turns critical (instability grows, then it closes at 0.9) only
     *       above size 3, which only a rift jar release reaches ({@code RiftJarBlockEntity},
     *       {@code addToRift}). The test does not simulate that growth;</li>
     *   <li>fluids: an item that holds a fluid by default (a water, lava or milk bucket, a honey
     *       bottle) gives that fluid, a stack that a source gives with a fluid in it (the kava
     *       bowl of the dealer) gives its fluid, and {@link #MACHINE_FLUIDS} lists the fluids a
     *       machine makes without a recipe;</li>
     *   <li>fluid containers: the filled form of a container ({@code filled_bucket},
     *       {@code filled_bowl}, {@code filled_glass_bottle}, the mod's cups) for a fluid that is
     *       suitable for it needs the empty container and that fluid.</li>
     * </ul>
     * Every mod fluid must be obtainable, except the fluids of {@link #COMPAT_TAG_RECIPES} while
     * their {@code c:} tag is empty. {@link #SOURCES_OUTSIDE_SIMULATION} lists the items whose
     * only source is one that the test does not simulate.
     * <p>Limits (Task 17 review M-2 and M-3):
     * <ul>
     *   <li>The seed holds every non-mod item, creative-only vanilla items included (spawn eggs,
     *       command blocks, barrier, light). No mod source needs one today, but the fixed point
     *       would not catch a mod source that did.</li>
     *   <li>Of the fluid attributes only {@code distillation} above 0 is modelled (it needs the
     *       distillery and a flask). Fermentation and maturation needs are not: the mash tub that
     *       makes a fluid also ferments it, and maturation needs only a barrel and time.</li>
     *   <li>A loot table needs only its owning block placed. An entity or other non-block table
     *       needs nothing (the entity is not required).</li>
     * </ul>
     */
    static void everyItemObtainable(GameTestHelper helper) {
        KnownGaps.start();
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Map<String, String> problems = new TreeMap<>();
        List<Source> sources = new ArrayList<>();

        Set<Block> worldgen = worldgenBlocks(server, problems);
        OrangeSunshine.LOGGER.info("[{}] world generation places {} mod blocks: {}", OBTAINABLE, worldgen.size(),
                worldgen.stream().map(block -> BuiltInRegistries.BLOCK.getKey(block).getPath()).sorted().toList());
        addRecipeSources(level, sources, problems);
        addLootSources(server, sources, problems);
        addTradeSources(helper, sources, problems);
        addHarvestSources(helper, new LootWalker(server), sources);
        addRiftSource(helper, sources);
        addFluidSources(sources, problems);
        addContainerSources(sources);

        Obtained obtained = fixedPoint(sources, worldgen);
        OrangeSunshine.LOGGER.info("[{}] {} sources, {} fired; {} mod items and {} fluids obtainable", OBTAINABLE, sources.size(),
                obtained.fired, modItems().stream().filter(obtained.items::contains).count(), obtained.fluids.size());

        for (Item item : modItems()) {
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            boolean outside = SOURCES_OUTSIDE_SIMULATION.containsKey(id);
            if (!obtained.items.contains(item) && !outside) {
                problems.put(id, "no source with every input obtainable gives it: " + unmetSources(sources, obtained, worldgen, item));
            } else if (obtained.items.contains(item) && outside) {
                problems.put(id, "listed in SOURCES_OUTSIDE_SIMULATION, but a simulated source gives it now: remove it");
            }
        }
        new TreeSet<>(SOURCES_OUTSIDE_SIMULATION.keySet()).stream()
                .filter(id -> item(OrangeSunshine.MOD_ID + ":" + id).isEmpty())
                .forEach(id -> problems.put(id, "listed in SOURCES_OUTSIDE_SIMULATION, but no such item is registered"));

        Set<SimpleFluid> compat = compatFluids(level);
        for (SimpleFluid fluid : SimpleFluid.all()) {
            if (fluid.isEmpty() || !isOurs(fluid.getId()) || obtained.fluids.contains(fluid)) {
                continue;
            }
            if (compat.contains(fluid)) {
                OrangeSunshine.LOGGER.info("[{}] fluid {} has no source while its COMPAT_TAG_RECIPES tag is empty", OBTAINABLE, fluid.getId());
            } else {
                List<String> unmet = sources.stream().filter(source -> source.givesFluids.contains(fluid))
                        .map(source -> source.missing(obtained, worldgen)).sorted().limit(4).toList();
                problems.put("fluid " + fluid.getId().getPath(), "no source with every input obtainable gives it: "
                        + (unmet.isEmpty() ? "no recipe, machine, trade or container gives it" : String.join("; ", unmet)));
            }
        }
        finish(helper, OBTAINABLE, problems);
    }

    /**
     * The machine item each mod recipe type needs, by recipe type id path. Vanilla recipe types
     * need nothing (crafting table and furnace are vanilla). The list is exact: a mod recipe type
     * that is not listed is a problem.
     */
    static final Map<String, String> RECIPE_TYPE_MACHINES = Map.of(
            "mashing", "mash_tub",
            "drying", "drying_table",
            "mortar_pestle_recipe", "mortar_pestle",
            "mixing", "mixing_table",
            "fridge", "fridge",
            "compound_extractor", "compound_extractor",
            "compound_compressor", "compound_compressor",
            "bunsen_burner", "bunsen_burner",
            "tray", "tray");

    /**
     * Fluids a machine makes without a recipe, mapped to the machine item and the code. The
     * fixed point counts the fluid when the machine is obtainable.
     */
    static final Map<String, String> MACHINE_FLUIDS = Map.of(
            "slurry", "mash_tub");

    /** The items, fluids and blocks the fixed point reached, and how many sources fired. */
    private record Obtained(Set<Item> items, Set<SimpleFluid> fluids, Set<Block> placed, int fired) {
        boolean placeable(Block block, Set<Block> worldgen) {
            return !isOurs(BuiltInRegistries.BLOCK.getKey(block)) || worldgen.contains(block) || placed.contains(block)
                    || block.asItem() != Items.AIR && items.contains(block.asItem());
        }
    }

    /**
     * One way to get items, fluids or a placed block: once every need is met, it gives its
     * outputs. Each entry of {@link #anyOf} is met by any one of its items; an empty entry never is.
     */
    private static final class Source {
        final String name;
        final List<Set<Item>> anyOf = new ArrayList<>();
        final Set<SimpleFluid> fluids = new HashSet<>();
        final Set<Block> blocks = new HashSet<>();
        final Set<Item> givesItems = new HashSet<>();
        final Set<SimpleFluid> givesFluids = new HashSet<>();
        final Set<Block> givesBlocks = new HashSet<>();

        Source(String name) {
            this.name = name;
        }

        Source needs(Collection<Item> items) {
            anyOf.add(Set.copyOf(items));
            return this;
        }

        Source needs(Item item) {
            return item == Items.AIR ? this : needs(List.of(item));
        }

        /** Gives the stack's item and, if it holds one, its fluid. */
        Source gives(ItemStack stack) {
            if (!stack.isEmpty()) {
                givesItems.add(stack.getItem());
                FluidContainer container = FluidContainer.of(stack.getItem(), null);
                if (container != null) {
                    SimpleFluid fluid = container.getFluid(stack);
                    if (!fluid.isEmpty()) {
                        givesFluids.add(fluid);
                    }
                }
            }
            return this;
        }

        boolean met(Set<Item> items, Set<SimpleFluid> obtainedFluids, Obtained state, Set<Block> worldgen) {
            for (Set<Item> options : anyOf) {
                if (options.stream().noneMatch(items::contains)) {
                    return false;
                }
            }
            return obtainedFluids.containsAll(fluids) && blocks.stream().allMatch(block -> state.placeable(block, worldgen));
        }

        /** What this source still lacks, for the problem text. */
        String missing(Obtained state, Set<Block> worldgen) {
            List<String> missing = new ArrayList<>();
            anyOf.stream().filter(options -> options.stream().noneMatch(state.items::contains))
                    .forEach(options -> missing.add(options.isEmpty() ? "an ingredient that matches no item"
                            : options.stream().map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).sorted().limit(3)
                                    .collect(Collectors.joining(" or "))));
            fluids.stream().filter(fluid -> !state.fluids.contains(fluid)).forEach(fluid -> missing.add("fluid " + fluid.getId()));
            blocks.stream().filter(block -> !state.placeable(block, worldgen))
                    .forEach(block -> missing.add("placed " + BuiltInRegistries.BLOCK.getKey(block)));
            return name + " needs " + String.join(", ", missing);
        }
    }

    /** Fires every source whose needs are met until none fires any more. */
    private static Obtained fixedPoint(List<Source> sources, Set<Block> worldgen) {
        Set<Item> items = new HashSet<>();
        BuiltInRegistries.ITEM.forEach(item -> {
            if (!isOurs(BuiltInRegistries.ITEM.getKey(item))) {
                items.add(item);
            }
        });
        Set<SimpleFluid> fluids = new HashSet<>();
        Set<Block> placed = new HashSet<>();
        boolean[] fired = new boolean[sources.size()];
        int count = 0;
        boolean changed = true;
        while (changed) {
            changed = false;
            Obtained state = new Obtained(items, fluids, placed, count);
            for (int i = 0; i < sources.size(); i++) {
                Source source = sources.get(i);
                if (!fired[i] && source.met(items, fluids, state, worldgen)) {
                    fired[i] = true;
                    count++;
                    changed = true;
                    items.addAll(source.givesItems);
                    fluids.addAll(source.givesFluids);
                    placed.addAll(source.givesBlocks);
                }
            }
        }
        return new Obtained(items, fluids, placed, count);
    }

    /** The sources that would give {@code item}, each with what it lacks, or that none gives it. */
    private static String unmetSources(List<Source> sources, Obtained state, Set<Block> worldgen, Item item) {
        List<String> unmet = sources.stream().filter(source -> source.givesItems.contains(item))
                .map(source -> source.missing(state, worldgen)).sorted().limit(4).toList();
        return unmet.isEmpty() ? "no recipe, loot table, trade, block use or fluid container gives it" : String.join("; ", unmet);
    }

    private static void addRecipeSources(ServerLevel level, List<Source> out, Map<String, String> problems) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Item distillery = item(OrangeSunshine.MOD_ID + ":distillery").orElse(Items.AIR);
        Item flask = item(OrangeSunshine.MOD_ID + ":flask").orElse(Items.AIR);
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            Identifier id = holder.id().identifier();
            Source source = new Source("recipe " + id);
            // A special recipe (the drying table, a fluid-only smelting recipe) has no recipe book
            // entry, and may have no placement info: only its declared ingredients count then.
            for (Ingredient ingredient : recipe.placementInfo().ingredients()) {
                source.needs(PSGameTests.items(ingredient));
            }
            if (!recipe.isSpecial() && recipe.placementInfo().isImpossibleToPlace()) {
                source.needs(List.of());
            }
            Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            if (type != null && isOurs(type)) {
                String machine = RECIPE_TYPE_MACHINES.get(type.getPath());
                Optional<Item> machineItem = machine == null ? Optional.empty() : item(OrangeSunshine.MOD_ID + ":" + machine);
                if (machineItem.isEmpty()) {
                    problems.put("recipe type " + type, "RECIPE_TYPE_MACHINES names no registered machine item for it");
                } else {
                    source.needs(machineItem.get());
                }
            }
            try {
                JsonElement json = Recipe.CODEC.encodeStart(ops, recipe).getOrThrow();
                if (json.isJsonObject()) {
                    for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                        if (entry.getKey().equals("result") || entry.getKey().equals("output")) {
                            collectItemIds(entry.getValue(), source.givesItems);
                            collectFluids(entry.getValue(), source.givesFluids, null);
                        } else {
                            boolean[] distilled = {false};
                            collectFluids(entry.getValue(), source.fluids, distilled);
                            if (distilled[0]) {
                                source.needs(distillery).needs(flask);
                            }
                        }
                    }
                }
            } catch (RuntimeException e) {
                if (isOurs(id)) {
                    problems.put("recipe " + id.getPath(), "its result cannot be read: " + e);
                }
            }
            // FluidIngredient.CODEC writes a plain fluid as a bare id string, with no "fluid" key
            // for collectFluids to find, so the fluid fields are read from the recipe itself.
            if (recipe instanceof FillRecepticalRecipe fill) {
                addFluid(fill.getOutputFluid(), source.givesFluids);
            }
            if (recipe instanceof MashingRecipe mashing) {
                addFluid(mashing.getPoolFluid(), source.fluids);
            }
            if (recipe instanceof SmeltingFluidRecipe smelting) {
                addFluid(smelting.getFluid(), source.fluids);
            }
            if (isOurs(id) && recipe instanceof CraftingRecipe crafting && crafting.getType() == RecipeType.CRAFTING) {
                try {
                    grid(crafting).map(input -> crafting.assemble(input, level.registryAccess()))
                            .ifPresent(source::gives);
                } catch (RuntimeException e) {
                    // every_recipe_craftable reports the recipe.
                }
            }
            out.add(source);
        }
    }

    private static void addFluid(FluidIngredient ingredient, Set<SimpleFluid> out) {
        if (!ingredient.fluid().isEmpty()) {
            out.add(ingredient.fluid());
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

    /**
     * The fluids named by {@code fluid} keys in {@code node} (a fluid ingredient, a fluid result,
     * a mash tub base fluid). {@code distilled[0]} becomes true when a fluid ingredient asks for a
     * {@code distillation} attribute above 0.
     */
    private static void collectFluids(JsonElement node, Set<SimpleFluid> out, boolean @Nullable [] distilled) {
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                if (entry.getKey().equals("fluid") && entry.getValue().isJsonPrimitive()) {
                    SimpleFluid fluid = SimpleFluid.byId(Identifier.tryParse(entry.getValue().getAsString()));
                    if (!fluid.isEmpty()) {
                        out.add(fluid);
                    }
                    if (distilled != null && object.has("attributes")
                            && object.get("attributes").toString().replaceAll("[^a-z0-9:]", "").matches(".*distillation:?[1-9].*")) {
                        distilled[0] = true;
                    }
                } else {
                    collectFluids(entry.getValue(), out, distilled);
                }
            }
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectFluids(element, out, distilled));
        }
    }

    private static void addLootSources(MinecraftServer server, List<Source> out, Map<String, String> problems) {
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
                    Source source = new Source("loot " + key.identifier());
                    if (owner != null) {
                        source.blocks.add(owner);
                    }
                    source.givesItems.addAll(loot.items(key).items());
                    out.add(source);
                });
        rolledByCode.forEach(path -> problems.put("loot " + OrangeSunshine.MOD_ID + ":" + path + "/orphan",
                "listed in CODE_ROLLED_LOOT_TABLES, but it is not an unowned blocks/ table: remove it"));
    }

    private static void addTradeSources(GameTestHelper helper, List<Source> out, Map<String, String> problems) {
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
                    Source source = new Source("trade " + listing.getClass().getSimpleName() + " " + offer.getResult());
                    source.needs(offer.getCostA().getItem());
                    if (!offer.getCostB().isEmpty()) {
                        source.needs(offer.getCostB().getItem());
                    }
                    out.add(source.gives(offer.getResult()));
                }
            } catch (RuntimeException e) {
                problems.put("trade " + listing.getClass().getName(), "threw " + e);
            }
        }
        trader.discard();
    }

    /**
     * Uses every mod block without a block entity, at every age, with each tool, and every
     * vanilla small flower with shears (the cut poppy mechanic of feature spec section 6). The
     * items a use drops or puts into the player's inventory count, and the block it turns into.
     */
    private static void addHarvestSources(GameTestHelper helper, LootWalker loot, List<Source> out) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<ItemStack> tools = List.of(ItemStack.EMPTY, new ItemStack(Items.SHEARS), new ItemStack(Items.BONE_MEAL),
                new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.GLASS_BOTTLE));
        for (Block block : modBlocks()) {
            if (block instanceof EntityBlock) {
                continue;
            }
            for (BlockState state : harvestStates(block)) {
                for (ItemStack tool : tools) {
                    useBlock(helper, player, loot, state, tool, out);
                }
            }
        }
        BuiltInRegistries.BLOCK.getTagOrEmpty(BlockTags.SMALL_FLOWERS).forEach(flower ->
                useBlock(helper, player, loot, flower.value().defaultBlockState(), new ItemStack(Items.SHEARS), out));
        clearArea(helper);
    }

    private static void useBlock(GameTestHelper helper, Player player, LootWalker loot, BlockState state, ItemStack tool, List<Source> out) {
        clearArea(helper);
        helper.setBlock(TARGET.below(), Blocks.FARMLAND);
        helper.setBlock(TARGET, state);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
        try {
            helper.useBlock(TARGET, player);
        } catch (RuntimeException e) {
            // A block that cannot be used this way gives nothing.
        }
        Source source = new Source("use " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " " + state.getValues()
                + " with " + (tool.isEmpty() ? "an empty hand" : BuiltInRegistries.ITEM.getKey(tool.getItem())));
        source.blocks.add(state.getBlock());
        source.needs(tool.getItem());
        // What the use drops, and what it puts into the player's inventory (a filled bottle).
        collectDrops(helper).forEach(source::gives);
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && !stack.is(tool.getItem())) {
                source.gives(stack.copy());
            }
        }
        player.getInventory().clearContent();
        Block after = helper.getBlockState(TARGET).getBlock();
        if (after != state.getBlock() && isOurs(BuiltInRegistries.BLOCK.getKey(after))) {
            source.givesBlocks.add(after);
            after.getLootTable().ifPresent(key -> source.givesItems.addAll(loot.items(key).items()));
        }
        if (!source.givesItems.isEmpty() || !source.givesBlocks.isEmpty() || !source.givesFluids.isEmpty()) {
            out.add(source);
        }
    }

    /**
     * A reality rift that finishes closing, with {@code riftSaltDropChance} at 1 for the run. It
     * counts only while the configuration lets rifts spawn and drop salt.
     */
    private static void addRiftSource(GameTestHelper helper, List<Source> out) {
        SubstanceConfig substances = OrangeSunshine.getConfig().balancing.substances;
        float chance = substances.riftSaltDropChance;
        if (chance <= 0 || OrangeSunshine.getConfig().balancing.randomTicksUntilRiftSpawn <= 0) {
            return;
        }
        substances.riftSaltDropChance = 1f;
        try {
            clearArea(helper);
            RealityRiftEntity rift = PSEntities.REALITY_RIFT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
            if (rift == null) {
                throw helper.assertionException("cannot create a reality rift");
            }
            rift.setPos(helper.absoluteVec(Vec3.atCenterOf(TARGET)));
            helper.getLevel().addFreshEntity(rift);
            rift.setRiftClosing(true);
            for (int i = 0; i < RIFT_TICKS && !rift.isRemoved(); i++) {
                rift.tick();
            }
            if (!rift.isRemoved()) {
                rift.discard();
            }
            // A spawned rift (size up to 1) turns critical and starts to close only after a rift
            // jar release grows it above size 3 (RiftJarBlockEntity, addToRift).
            Source source = new Source("a closing reality rift").needs(item(OrangeSunshine.MOD_ID + ":rift_jar").orElseThrow());
            collectDrops(helper).forEach(source::gives);
            out.add(source);
        } finally {
            substances.riftSaltDropChance = chance;
        }
    }

    /** Manual rift ticks until it must have closed: it shrinks by 1/20 per tick from at most 1. */
    private static final int RIFT_TICKS = 200;

    /** Items that hold a fluid by default give it, and {@link #MACHINE_FLUIDS}. */
    private static void addFluidSources(List<Source> out, Map<String, String> problems) {
        for (Item item : BuiltInRegistries.ITEM) {
            FluidContainer container = FluidContainer.of(item, null);
            if (container != null) {
                Source source = new Source("the fluid in " + BuiltInRegistries.ITEM.getKey(item)).needs(item);
                source.gives(item.getDefaultInstance());
                source.givesItems.remove(item);
                if (!source.givesFluids.isEmpty()) {
                    out.add(source);
                }
            }
        }
        MACHINE_FLUIDS.forEach((fluidPath, machine) -> {
            SimpleFluid fluid = SimpleFluid.byId(OrangeSunshine.id(fluidPath));
            Optional<Item> machineItem = item(OrangeSunshine.MOD_ID + ":" + machine);
            if (fluid.isEmpty() || machineItem.isEmpty()) {
                problems.put("machine fluid " + fluidPath, "MACHINE_FLUIDS names an unknown fluid or machine " + machine);
                return;
            }
            Source source = new Source(machine + " makes " + fluidPath).needs(machineItem.get());
            source.givesFluids.add(fluid);
            out.add(source);
        });
    }

    /** The filled form of every fluid container (vanilla or mod) for every fluid it can hold. */
    private static void addContainerSources(List<Source> out) {
        for (Item item : BuiltInRegistries.ITEM) {
            FluidContainer container = FluidContainer.of(item, null);
            if (container == null) {
                continue;
            }
            for (SimpleFluid fluid : SimpleFluid.all()) {
                if (!fluid.isEmpty() && fluid.isSuitableContainer(container)) {
                    Source source = new Source("fill " + BuiltInRegistries.ITEM.getKey(item) + " with " + fluid.getId())
                            .needs(container.asEmpty());
                    source.fluids.add(fluid);
                    source.givesItems.add(container.asFilled(fluid));
                    out.add(source);
                }
            }
        }
    }

    /** The fluid results of {@link #COMPAT_TAG_RECIPES} whose tag is empty in this run. */
    private static Set<SimpleFluid> compatFluids(ServerLevel level) {
        Set<SimpleFluid> fluids = new HashSet<>();
        COMPAT_TAG_RECIPES.forEach((recipe, tag) -> {
            if (!tagEmpty(tag)) {
                return;
            }
            level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, OrangeSunshine.id(recipe)))
                    .filter(holder -> holder.value() instanceof FillRecepticalRecipe)
                    .ifPresent(holder -> addFluid(((FillRecepticalRecipe) holder.value()).getOutputFluid(), fluids));
        });
        return fluids;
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
        KnownGaps.start();
        ServerLevel level = helper.getLevel();
        Map<String, String> problems = new TreeMap<>();
        int crafting = 0;
        Set<String> compat = new TreeSet<>(COMPAT_TAG_RECIPES.keySet());
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            Identifier id = holder.id().identifier();
            if (!isOurs(id)) {
                continue;
            }
            Recipe<?> recipe = holder.value();
            if (!recipe.isSpecial() && recipe.placementInfo().isImpossibleToPlace()) {
                String tag = COMPAT_TAG_RECIPES.get(id.getPath());
                if (tag == null || !tagEmpty(tag) || !usesTag(level, holder, tag)) {
                    problems.put(id.getPath() + "/placement", "an ingredient of this " + BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())
                            + " recipe matches no item");
                } else {
                    OrangeSunshine.LOGGER.info("[{}] {} cannot be placed while #{} is empty (COMPAT_TAG_RECIPES)", RECIPES, id.getPath(), tag);
                }
            }
            if (COMPAT_TAG_RECIPES.containsKey(id.getPath())) {
                compat.remove(id.getPath());
                String tag = COMPAT_TAG_RECIPES.get(id.getPath());
                if (!usesTag(level, holder, tag)) {
                    problems.put(id.getPath() + "/compat", "listed in COMPAT_TAG_RECIPES with #" + tag + ", but its ingredients do not name that tag");
                }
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
        compat.forEach(path -> problems.put(path + "/compat", "listed in COMPAT_TAG_RECIPES, but no such recipe is loaded"));
        helper.assertTrue(crafting > 0, "no orangesunshine crafting recipes loaded");
        finish(helper, RECIPES, problems);
    }

    /** True when the item tag {@code tag} has no item in this run. */
    private static boolean tagEmpty(String tag) {
        return !BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, Identifier.parse(tag))).iterator().hasNext();
    }

    /** True when every ingredient of the recipe is {@code #tag}. */
    private static boolean usesTag(ServerLevel level, RecipeHolder<?> holder, String tag) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        JsonElement json = Recipe.CODEC.encodeStart(ops, holder.value()).getOrThrow();
        JsonElement ingredients = json.getAsJsonObject().get("ingredients");
        if (ingredients == null || !ingredients.isJsonArray() || ingredients.getAsJsonArray().isEmpty()) {
            return false;
        }
        for (JsonElement ingredient : ingredients.getAsJsonArray()) {
            if (!ingredient.isJsonPrimitive() || !ingredient.getAsString().equals("#" + tag)) {
                return false;
            }
        }
        return true;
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
     * Every item whose use applies a substance or a game-only state doses the player who uses it,
     * and every drug fluid has a container that consumes it. The expected doses come from the
     * substance files ({@link SubstanceIndex}, FS 4.2): the dose of the item itself, the dose of
     * each item that a {@link BongItem} smokes ({@code via} sources, the device filled with water,
     * the item in the off hand), and the dose of each {@link DrugFluid} in a {@link DrinkableItem}
     * (cups, bottles, syringes) in each variant the fluid offers ({@code getDefaultStacks}, one
     * variant per set of doses). The game-only states (FS 4.8, {@link GameOnlyEffects#TYPES}) keep
     * their legacy influences: an {@link EdibleItem}'s game-only state, the legacy consumables of a
     * {@link BongItem}, and the game-only per-liter influences of a fluid.
     *
     * <p>A container holds a fluid when the fluid calls it suitable
     * ({@code SimpleFluid.isSuitableContainer}) or when a crafting fill recipe that the recipe
     * manager returns for its own grid puts the fluid into it (its receptical ingredient). The expected answer of {@code use} comes from the fluid
     * settings and the container's consumption type: a drinking container accepts a drinkable
     * fluid, an injecting container accepts an injectable fluid, and it refuses the others. A
     * container item with its own dose (a filled syringe, FS 15.14) injects that dose instead of a fluid.
     *
     * <p>A mock server player (joined through {@code PlayerList.placeNewPlayer}, survival,
     * hungry) uses the item through {@code ItemStack.use}, then {@code ItemStack.finishUsingItem}
     * runs. Each expected dose must then hold exactly the units of its tier, and the drug state
     * ticks until every game-only level is above 0, for at most the longest influence delay.
     * Problem keys:
     * <ul>
     *   <li>{@code <case>/refused}, {@code <case>/accepted}: {@code use} did not give the expected answer;</li>
     *   <li>{@code <case>/no_dose}, {@code <case>/units}: an accepted use did not dose a substance, or dosed other units than its tier;</li>
     *   <li>{@code <case>/no_effect}, {@code <case>/died}, {@code <case>/threw}: an accepted use did not raise its game-only states;</li>
     *   <li>{@code <item>/no_dose}: an edible or smokeable item has neither a dose nor a game-only state;</li>
     *   <li>{@code <fluid>/no_consumer}: no container that holds the drug fluid consumes it and doses it;</li>
     *   <li>{@code <container>/no_consumable_fluid}: the container consumes none of the fluids it holds.</li>
     * </ul>
     */
    static void everyConsumableAppliesItsSubstance(GameTestHelper helper) {
        KnownGaps.start();
        SubstanceIndex index = SubstanceManager.current();
        Map<String, String> problems = new TreeMap<>();
        Map<SimpleFluid, Set<Item>> filled = fillRecipeContainers(helper.getLevel());
        List<Consumption> cases = new ArrayList<>();
        for (Item item : modItems()) {
            consumptions(item, index, filled, cases::add, problems);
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
                        }
                        if (consumption.container() != null) {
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
        Set<String> drugFluids = drugFluidsWithEffect(index);
        for (String fluid : drugFluids) {
            if (!effective.contains("fluid " + fluid)) {
                problems.put(fluid + "/no_consumer",
                        "no container that holds it (suitable or by a fill recipe) consumes it and doses it");
            }
        }
        for (Consumption consumption : cases) {
            if (consumption.container() != null && !effective.contains("container " + consumption.container())) {
                problems.put(consumption.container() + "/no_consumable_fluid",
                        "it consumes none of the drug fluids it holds (suitable or by a fill recipe)");
            }
        }
        OrangeSunshine.LOGGER.info("[{}] {} cases, {} dosed as expected, {} refused as the fluid settings expect, {} drug fluids checked",
                CONSUMABLES, cases.size(), effects, refusedAsExpected, drugFluids.size());
        finish(helper, CONSUMABLES, problems);
    }

    /**
     * One use of an item: the stack in the main hand, the stack in the off hand, the substance
     * doses that the substance files expect, the game-only influences that its code declares, and
     * whether {@code use} must accept it. For a container case, {@code fluid} names the drug fluid
     * (else null). {@code container} names the container item when the case can show that it
     * consumes what it holds (else null).
     */
    private record Consumption(String name, ItemStack stack, ItemStack offhand, List<SecondaryLookup> doses,
            List<DrugInfluence> influences, boolean accepts, @Nullable String fluid, @Nullable String container) {
        static Consumption item(String name, ItemStack stack, ItemStack offhand, List<SecondaryLookup> doses,
                List<DrugInfluence> influences) {
            return new Consumption(name, stack, offhand, doses, influences, true, null, null);
        }
    }

    /** The result of one use: {@code effect}, {@code refused_as_expected}, or a problem of kind {@code kind}. */
    private record Outcome(String kind, @Nullable String problem) {
        static Outcome ok(String kind) {
            return new Outcome(kind, null);
        }
    }

    /** The primary dose and the secondary doses ({@code also}) of {@code dose}, or none. */
    private static List<SecondaryLookup> doses(Optional<DoseLookup> dose) {
        List<SecondaryLookup> doses = new ArrayList<>();
        dose.ifPresent(lookup -> {
            doses.add(new SecondaryLookup(lookup.substance(), lookup.route(), lookup.tier()));
            doses.addAll(lookup.also());
        });
        return doses;
    }

    /** The game-only per-liter influences ({@link GameOnlyEffects#TYPES}) of {@code stack}, of a level above 0. */
    private static List<DrugInfluence> gameOnlyInfluences(DrugFluid drug, ItemStack stack) {
        List<DrugInfluence> influences = new ArrayList<>();
        drug.getDrugInfluencesPerLiter(stack, influence -> {
            if (GameOnlyEffects.TYPES.contains(influence.getDrugType()) && influence.getMaxInfluence() > 0) {
                influences.add(influence);
            }
        });
        return influences;
    }

    /** The ids of the drug fluids that dose a substance or a game-only state in at least one of their variants, sorted. */
    private static Set<String> drugFluidsWithEffect(SubstanceIndex index) {
        Set<String> fluids = new TreeSet<>();
        for (SimpleFluid fluid : SimpleFluid.all()) {
            if (fluid instanceof DrugFluid drug) {
                fluid.getDefaultStacks(FluidContainer.UNLIMITED, stack -> {
                    if (drug.getDose(stack, index).isPresent() || !gameOnlyInfluences(drug, stack).isEmpty()) {
                        fluids.add(fluid.getId().getPath());
                    }
                });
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

    private static void consumptions(Item item, SubstanceIndex index, Map<SimpleFluid, Set<Item>> filled,
            Consumer<Consumption> out, Map<String, String> problems) {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        String id = key.getPath();
        if (item instanceof BongItem bong) {
            ItemStack device = ItemDoseTests.device(item);
            for (Item smoked : smokedBy(index, key)) {
                ItemStack offhand = new ItemStack(smoked);
                out.accept(Consumption.item(id + " with " + BuiltInRegistries.ITEM.getKey(smoked).getPath(),
                        device, offhand, doses(index.forItem(device, offhand)), List.of()));
            }
            for (BongItem.Consumable consumable : bong.consumables) {
                ItemStack consumed = consumable.consumedItem().copy();
                out.accept(Consumption.item(id + " with " + BuiltInRegistries.ITEM.getKey(consumed.getItem()).getPath(),
                        device, consumed, List.of(), consumable.drugInfluences().apply(consumed)));
            }
            return;
        }
        // A block item that is not eaten doses through its block (coke_cake): ItemDoseTests covers it.
        boolean placedToDose = item instanceof BlockItem && !new ItemStack(item).has(DataComponents.CONSUMABLE);
        List<SecondaryLookup> own = placedToDose ? List.of() : doses(index.forItem(new ItemStack(item), ItemStack.EMPTY));
        List<DrugInfluence> gameOnly = item instanceof EdibleItem edible ? edible.getGameOnlyState().stream().toList() : List.of();
        if (!own.isEmpty() || !gameOnly.isEmpty()) {
            // A container with its own dose (a filled syringe) consumes what it holds through that dose.
            out.accept(new Consumption(id, new ItemStack(item), ItemStack.EMPTY, own, gameOnly, true, null,
                    item instanceof DrinkableItem ? id : null));
        } else if (item instanceof EdibleItem || item instanceof SmokeableItem) {
            problems.put(id + "/no_dose", "it is " + item.getClass().getSimpleName()
                    + ", but the substance files give it no dose and it has no game-only state");
        } else if (item instanceof DrinkableItem container) {
            ConsumableFluid.ConsumptionType type = container.getConsumptionType();
            for (SimpleFluid fluid : SimpleFluid.all()) {
                if (!(fluid instanceof DrugFluid drug)
                        || !fluid.isSuitableContainer(container) && !filled.getOrDefault(fluid, Set.of()).contains(item)) {
                    continue;
                }
                boolean accepts = type == ConsumableFluid.ConsumptionType.DRINK ? drug.isDrinkable() : drug.isInjectable();
                String fluidId = fluid.getId().getPath();
                Set<String> seen = new HashSet<>();
                fluid.getDefaultStacks(container, stack -> {
                    List<SecondaryLookup> doses = doses(drug.getDose(stack, index));
                    List<DrugInfluence> influences = gameOnlyInfluences(drug, stack);
                    List<String> names = new ArrayList<>(doseNames(index, doses));
                    names.addAll(drugNames(influences));
                    String effect = names.toString();
                    if ((!doses.isEmpty() || !influences.isEmpty()) && seen.add(effect)) {
                        out.accept(new Consumption(id + " of " + fluidId + " " + effect,
                                stack, ItemStack.EMPTY, doses, influences, accepts, fluidId, id));
                    }
                });
            }
        }
    }

    /** The registered items that the substance files smoke with {@code device} ({@code via} sources), sorted by id. */
    private static List<Item> smokedBy(SubstanceIndex index, Identifier device) {
        Set<Identifier> items = new TreeSet<>();
        for (int s = 0; s < index.size(); s++) {
            for (SubstanceRoute route : index.get(s).routes()) {
                for (DoseSource source : route.sources()) {
                    if (source.via().filter(device::equals).isPresent()) {
                        source.item().ifPresent(items::add);
                    }
                }
            }
        }
        return items.stream().flatMap(item -> BuiltInRegistries.ITEM.getOptional(item).stream()).toList();
    }

    private static List<String> doseNames(SubstanceIndex index, List<SecondaryLookup> doses) {
        return doses.stream().map(dose -> index.get(dose.substance()).id().getPath() + ":" + dose.tier().getSerializedName()).toList();
    }

    private static Outcome consume(GameTestHelper helper, ServerPlayer player, Consumption consumption) {
        ServerLevel level = helper.getLevel();
        ItemDoseTests.reset(player);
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
        SubstanceState state = properties.getSubstances();
        SubstanceIndex index = SubstanceManager.current();
        for (SecondaryLookup dose : consumption.doses()) {
            float units = state.effectiveUnits(dose.substance());
            String substance = index.get(dose.substance()).id().getPath();
            if (units == 0f) {
                return new Outcome("no_dose", "using it did not dose " + substance);
            }
            if (units != dose.tier().units()) {
                return new Outcome("units", substance + " has " + units + " units, expected " + dose.tier().units()
                        + " (" + dose.tier().getSerializedName() + ")");
            }
        }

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

    /** Fails for every problem that {@link #KNOWN_GAPS} does not list for {@code test} ({@link KnownGaps#finish}). */
    private static void finish(GameTestHelper helper, String test, Map<String, String> problems) {
        KnownGaps.finish(helper, test, KNOWN_GAPS.getOrDefault(test, Map.of()), FINDINGS, problems);
    }

    /**
     * A mock server player that joined through {@code PlayerList.placeNewPlayer}, in survival, so
     * advancements and stats work as for a real player. While it is in the game,
     * {@link RecordingNetworkHelper} records the mod's payloads instead of sending them: the mock
     * connection has no client, and NeoForge refuses a payload on a connection that did not
     * negotiate the channel. {@link #close} removes the player and restores the network helper.
     */
    record MockServerPlayer(ServerPlayer player, NetworkHelper network, EmbeddedChannel channel) implements AutoCloseable {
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
    static List<ItemStack> collectDrops(GameTestHelper helper) {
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
    static void clearArea(GameTestHelper helper) {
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
    static List<Item> modItems() {
        return BuiltInRegistries.ITEM.stream()
                .filter(item -> isOurs(BuiltInRegistries.ITEM.getKey(item)))
                .sorted((a, b) -> BuiltInRegistries.ITEM.getKey(a).compareTo(BuiltInRegistries.ITEM.getKey(b)))
                .toList();
    }

    /** The mod's blocks, sorted by id. */
    static List<Block> modBlocks() {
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

    static boolean isOurs(Identifier id) {
        return id.getNamespace().equals(OrangeSunshine.MOD_ID);
    }

    private static String stripMinecraft(String id) {
        return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
    }

    static boolean modResourceExists(String path) {
        Optional<InputStream> stream = Services.platform().openModResource(path);
        stream.ifPresent(RegistryCoverageTests::closeQuietly);
        return stream.isPresent();
    }

    /** Parses a JSON file of the mod jar. A file that is not valid JSON counts as missing. */
    static Optional<JsonElement> readModJson(String path) {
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
    record LootItems(Set<Item> items, boolean dynamic) {
        static final LootItems NONE = new LootItems(Set.of(), false);
    }

    /**
     * Reads loot tables through their pools ({@link LootTableAccessor}) encoded as JSON:
     * {@code minecraft:item} entries, the items of {@code minecraft:tag} entries, and the
     * tables that {@code minecraft:loot_table} entries nest, by key or inline.
     */
    static final class LootWalker {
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
}
