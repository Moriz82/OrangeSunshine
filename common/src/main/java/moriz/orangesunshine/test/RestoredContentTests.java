package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.DrugCropBlock;
import moriz.orangesunshine.block.PeyoteBlock;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.item.BlotterSheetItem;
import moriz.orangesunshine.item.BongItem;
import moriz.orangesunshine.item.EdibleItem;
import moriz.orangesunshine.substance.DoseSource;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Substance;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceRoute;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * GameTests for the restored crops and items of Plan 3 Task 10 (feature spec sections 6, 7 and
 * 9.2): the shroom tag, peyote seeds, the wild kava plant, the ergot drop, the cut poppy and San
 * Pedro shear mechanics, and that every item of the mod has a use.
 */
final class RestoredContentTests {
    static final String SHROOMS_TAG = "shrooms_tag_resolves_both_items";
    static final String PEYOTE_SEEDS = "peyote_seeds_place_peyote_plant";
    static final String KAVA = "kava_plant_drops_root";
    static final String ERGOT = "mature_wheat_can_drop_ergot";
    static final String EVERY_USE = "every_item_has_use";
    static final String POPPY = "shears_cut_poppy_and_bottle_collects_opium";
    static final String SAN_PEDRO = "shears_take_san_pedro_cutting";
    static final String SAN_PEDRO_STACK = "san_pedro_grows_on_itself";
    static final String PLANT_LOOT = "restored_plant_loot";

    private static final String FINDINGS = "docs/playtest-findings.md (Registry coverage GameTests)";

    /** Known gaps of {@link #EVERY_USE}, exact like the other {@link KnownGaps} lists. */
    static final Map<String, String> USE_GAPS = new KnownGaps.Builder().build();

    /**
     * Items whose only use is one the test does not simulate, with their use from the feature spec
     * section 6 "Use" column. The list is exact: the test fails if an entry has another use too, or
     * is not registered.
     */
    static final Map<String, String> MANUAL_USES = Map.of(
            "bag_o_vomit", "existing SuspiciousItem behaviour (eat: nausea)",
            "furosemide", "inject: flushes oral doses still in the stomach (4.7)",
            "naloxone", "inject: clears opioids (4.7)",
            "paper_bag", "vomit into it (no mess)");

    /** Mature wheat or rye drops ergot at this config chance in {@link #matureWheatCanDropErgot}. */
    private static final float CERTAIN = 1.0f;
    private static final BlockPos PLANT = RegistryCoverageTests.TARGET;
    /** A San Pedro is mature at the last cactus age. */
    private static final int SAN_PEDRO_MAX_AGE = 15;
    /** The age at which a vanilla cactus may grow a cactus flower on its top. */
    private static final int CACTUS_FLOWER_AGE = 8;
    /** Random ticks at {@link #CACTUS_FLOWER_AGE}. A vanilla cactus flowers at 10 % per tick, so 100 ticks flower with near certainty. */
    private static final int FLOWER_TRIES = 100;
    /** The shape update schedules the survival check 1 tick later. */
    private static final int SURVIVAL_CHECK_TICKS = 3;

    private RestoredContentTests() {
    }

    /** FS 15.10: the tag {@code drugs/shrooms} holds both shroom items, and its file marks none optional. */
    static void shroomsTagResolvesBothItems(GameTestHelper helper) {
        TagKey<Item> shrooms = TagKey.create(Registries.ITEM, OrangeSunshine.id("drugs/shrooms"));
        for (String id : List.of("red_shrooms", "brown_shrooms")) {
            helper.assertTrue(new ItemStack(item(helper, id)).is(shrooms), "tag drugs/shrooms holds " + id);
        }
        JsonElement json = RegistryCoverageTests.readModJson("data/orangesunshine/tags/item/drugs/shrooms.json")
                .orElseThrow(() -> helper.assertionException("tags/item/drugs/shrooms.json is missing"));
        helper.assertFalse(json.toString().contains("\"required\""), "tags/item/drugs/shrooms.json has no \"required\" field: " + json);
        helper.succeed();
    }

    /** FS 6: peyote seeds plant the peyote plant on sand, and peyote is food. */
    static void peyoteSeedsPlacePeyotePlant(GameTestHelper helper) {
        Block plant = block(helper, "peyote_plant");
        helper.setBlock(PLANT.below(), Blocks.SAND);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(helper, "peyote_seeds")));
        helper.placeAt(player, player.getMainHandItem(), PLANT.below(), Direction.UP);
        helper.assertBlockPresent(plant, PLANT);
        helper.assertValueEqual(item(helper, "peyote_seeds"), plant.asItem(), "the item of peyote_plant");
        helper.assertTrue(new ItemStack(item(helper, "peyote")).has(DataComponents.FOOD), "peyote is food");
        RegistryCoverageTests.clearArea(helper);
        helper.succeed();
    }

    /** FS 6 and judgment call 13: the wild kava plant drops kava root, which chewed gives kava at the light tier. */
    static void kavaPlantDropsRoot(GameTestHelper helper) {
        Block kava = block(helper, "kava_plant");
        Item root = item(helper, "kava_root");
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(PLANT.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(PLANT, kava);
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        List<ItemStack> drops = RegistryCoverageTests.collectDrops(helper);
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(root)), "breaking kava_plant drops kava_root, dropped " + drops);
        RegistryCoverageTests.clearArea(helper);
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            ItemDoseTests.reset(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(root));
            ItemDoseTests.useOnce(helper, player);
            int substance = SubstanceManager.current().indexOf(OrangeSunshine.id("kava"));
            helper.assertValueEqual(Optional.of(PotencyTier.LIGHT), ItemDoseTests.state(player).tier(substance), "kava tier after chewing kava_root");
        }
        helper.succeed();
    }

    /** FS judgment call 21: with {@code ergotDropChance} 1, mature wheat and mature rye drop ergot; young wheat never does. */
    static void matureWheatCanDropErgot(GameTestHelper helper) {
        Item ergot = item(helper, "ergorot_infected_wheat");
        SubstanceConfig substances = OrangeSunshine.getConfig().balancing.substances;
        float chance = substances.ergotDropChance;
        substances.ergotDropChance = CERTAIN;
        try {
            for (Block crop : List.of(Blocks.WHEAT, block(helper, "rye_crop"))) {
                CropBlock cropBlock = (CropBlock) crop;
                helper.assertTrue(breakCrop(helper, cropBlock.getStateForAge(cropBlock.getMaxAge())).stream().anyMatch(stack -> stack.is(ergot)),
                        "mature " + BuiltInRegistries.BLOCK.getKey(crop) + " drops ergorot_infected_wheat at ergotDropChance 1");
                helper.assertFalse(breakCrop(helper, cropBlock.getStateForAge(0)).stream().anyMatch(stack -> stack.is(ergot)),
                        "young " + BuiltInRegistries.BLOCK.getKey(crop) + " never drops ergorot_infected_wheat");
            }
        } finally {
            substances.ergotDropChance = chance;
        }
        try {
            substances.ergotDropChance = 0f;
            helper.assertFalse(breakCrop(helper, ((CropBlock) Blocks.WHEAT).getStateForAge(((CropBlock) Blocks.WHEAT).getMaxAge())).stream().anyMatch(stack -> stack.is(ergot)),
                    "mature wheat never drops ergorot_infected_wheat at ergotDropChance 0");
        } finally {
            substances.ergotDropChance = chance;
        }
        helper.succeed();
    }

    /** FS section 6 (L16 mechanic): shears turn a poppy into a cut poppy, and a glass bottle on a mature cut poppy collects opium. */
    static void shearsCutPoppyAndBottleCollectsOpium(GameTestHelper helper) {
        Block cutPoppy = block(helper, "cut_poppy");
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(PLANT.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(PLANT, Blocks.POPPY);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        helper.useBlock(PLANT, player);
        helper.assertBlockPresent(cutPoppy, PLANT);
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "cutting the poppy wears the shears");

        helper.setBlock(PLANT, helper.getBlockState(PLANT).setValue(BlockStateProperties.AGE_3, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        helper.useBlock(PLANT, player);
        Item opium = item(helper, "opium_bottle_0");
        helper.assertTrue(player.getInventory().contains(new ItemStack(opium)), "a glass bottle on a mature cut poppy gives opium_bottle_0");
        helper.assertBlockNotPresent(cutPoppy, PLANT);
        RegistryCoverageTests.clearArea(helper);
        helper.succeed();
    }

    /** FS section 6: shears on a mature San Pedro cut a {@code san_pedro_plant} cutting; a young one gives nothing. */
    static void shearsTakeSanPedroCutting(GameTestHelper helper) {
        Block sanPedro = block(helper, "san_pedro_plant");
        Item cutting = item(helper, "san_pedro_plant");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int age : List.of(0, SAN_PEDRO_MAX_AGE)) {
            RegistryCoverageTests.clearArea(helper);
            helper.setBlock(PLANT.below(), Blocks.SAND);
            helper.setBlock(PLANT, sanPedro.defaultBlockState().setValue(BlockStateProperties.AGE_15, age));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
            helper.useBlock(PLANT, player);
            boolean cut = RegistryCoverageTests.collectDrops(helper).stream().anyMatch(stack -> stack.is(cutting));
            helper.assertValueEqual(age == SAN_PEDRO_MAX_AGE, cut, "shears on a San Pedro at age " + age + " cut a san_pedro_plant");
            helper.assertBlockPresent(sanPedro, PLANT);
        }
        helper.assertValueEqual(0, helper.getBlockState(PLANT).getValue(BlockStateProperties.AGE_15), "the cut San Pedro starts again at age 0");
        RegistryCoverageTests.clearArea(helper);
        helper.succeed();
    }

    /**
     * Ruling P3-R46: a San Pedro stands on a San Pedro or on sand. The top segment of a two-high
     * San Pedro on sand survives a shape update, and broken alone it drops {@code san_pedro}
     * (ruling P3-R41). A San Pedro never grows a vanilla cactus flower: the 1.20.1 plant had none,
     * and the flower cannot stand on it, so it would break at once and drop a free {@code cactus_flower}.
     */
    static void sanPedroGrowsOnItself(GameTestHelper helper) {
        Block sanPedro = block(helper, "san_pedro_plant");
        Item sanPedroItem = item(helper, "san_pedro");
        BlockPos top = PLANT.above();
        ServerLevel level = helper.getLevel();
        // Sand falls, so a solid block holds it up while the test waits for ticks.
        BlockPos floor = PLANT.below(2);
        BlockState floorBefore = helper.getBlockState(floor);
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(PLANT.below(), Blocks.SAND);
        helper.setBlock(PLANT, sanPedro);
        helper.setBlock(top, sanPedro);
        // The shape update that the top segment gets when the block above it changes.
        level.neighborShapeChanged(Direction.UP, helper.absolutePos(top), helper.absolutePos(top.above()),
                Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL, Block.UPDATE_LIMIT);
        helper.runAfterDelay(SURVIVAL_CHECK_TICKS, () -> {
            helper.assertBlockPresent(sanPedro, top);
            level.destroyBlock(helper.absolutePos(top), true);
            List<ItemStack> drops = RegistryCoverageTests.collectDrops(helper);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(sanPedroItem),
                    "the top San Pedro segment broken alone drops san_pedro, dropped " + drops);
            helper.assertBlockPresent(sanPedro, PLANT);

            BlockPos above = helper.absolutePos(top);
            for (int i = 0; i < FLOWER_TRIES; i++) {
                helper.setBlock(PLANT, sanPedro.defaultBlockState().setValue(BlockStateProperties.AGE_15, CACTUS_FLOWER_AGE));
                helper.getBlockState(PLANT).randomTick(level, helper.absolutePos(PLANT), level.getRandom());
                // A vanilla cactus flower placed here breaks at once on a San Pedro, so look for its drop too.
                List<ItemStack> grown = RegistryCoverageTests.collectDrops(helper);
                helper.assertTrue(level.getBlockState(above).isAir() && grown.isEmpty(),
                        "a San Pedro at age 8 grows nothing on its top, got " + level.getBlockState(above) + " and drops " + grown);
                helper.assertValueEqual(CACTUS_FLOWER_AGE + 1, helper.getBlockState(PLANT).getValue(BlockStateProperties.AGE_15),
                        "a San Pedro at age 8 ages after a random tick");
            }
            RegistryCoverageTests.clearArea(helper);
            helper.setBlock(floor, floorBefore);
            helper.succeed();
        });
    }

    /**
     * Every item of the mod has a use (FS section 6, "Use"): a substance file or game-only state
     * doses it, a recipe consumes it, it places a block, it is a tool, weapon, armor or projectile,
     * it is a boat, it is a printed blotter sheet that tears into tabs (FS 6.1), it is in {@link #MANUAL_USES}, or
     * a composter takes it.
     */
    static void everyItemHasAUse(GameTestHelper helper) {
        KnownGaps.start();
        ServerLevel level = helper.getLevel();
        Set<Item> doses = doseSources();
        Set<Item> ingredients = recipeIngredients(level);
        Map<String, String> problems = new TreeMap<>();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos composter = new BlockPos(1, 1, 1);
        for (Item item : RegistryCoverageTests.modItems()) {
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            ItemStack stack = new ItemStack(item);
            List<String> uses = new ArrayList<>();
            if (doses.contains(item)) {
                uses.add("dose");
            }
            if (ingredients.contains(item)) {
                uses.add("recipe ingredient");
            }
            if (item instanceof BlockItem) {
                uses.add("block item");
            }
            if (stack.has(DataComponents.TOOL) || stack.has(DataComponents.WEAPON) || stack.has(DataComponents.EQUIPPABLE)
                    || item instanceof ProjectileItem) {
                uses.add("tool");
            }
            if (item instanceof BoatItem) {
                // FS 6: the juniper boats place a boat entity; JuniperBoatTests simulates it.
                uses.add("boat");
            }
            if (item instanceof BlotterSheetItem) {
                // FS 6.1: sneak + use tears off a tab; BlotterSheetTests simulates it.
                uses.add("tear");
            }
            if (MANUAL_USES.containsKey(id)) {
                if (!uses.isEmpty()) {
                    problems.put(id + "/manual", "listed in MANUAL_USES, but it has another use (" + String.join(", ", uses) + "): remove it");
                }
                uses.add("manual");
            }
            if (uses.isEmpty() && composts(helper, player, composter, item)) {
                uses.add("compost");
            }
            if (uses.isEmpty()) {
                problems.put(id + "/no_use", "no dose, recipe, block, tool, boat, manual use or compost chance uses it");
            }
        }
        helper.setBlock(composter, Blocks.AIR);
        MANUAL_USES.keySet().stream()
                .filter(id -> BuiltInRegistries.ITEM.getOptional(OrangeSunshine.id(id)).isEmpty())
                .forEach(id -> problems.put(id + "/manual", "listed in MANUAL_USES, but no such item is registered"));
        KnownGaps.finish(helper, EVERY_USE, USE_GAPS, FINDINGS, problems);
    }

    /** Items a substance file names as a source or device, game-only edible items, and bong consumables. */
    private static Set<Item> doseSources() {
        Set<Item> out = new HashSet<>();
        for (Substance substance : SubstanceManager.current().substances()) {
            for (SubstanceRoute route : substance.routes()) {
                for (DoseSource source : route.sources()) {
                    source.item().flatMap(BuiltInRegistries.ITEM::getOptional).ifPresent(out::add);
                    source.via().flatMap(BuiltInRegistries.ITEM::getOptional).ifPresent(out::add);
                }
            }
        }
        for (Item item : RegistryCoverageTests.modItems()) {
            if (item instanceof EdibleItem edible && edible.getGameOnlyState().isPresent()) {
                out.add(item);
            }
            if (item instanceof BongItem bong) {
                bong.consumables.forEach(consumable -> out.add(consumable.consumedItem().getItem()));
            }
        }
        return out;
    }

    /**
     * Items that a loaded recipe consumes: every item id or {@code #tag} in the encoded recipe,
     * outside its result and output, its type and group, and any fluid (a fluid id can equal an
     * item id, like the tomato fluid and item).
     */
    private static Set<Item> recipeIngredients(ServerLevel level) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Set<Item> out = new HashSet<>();
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            Recipe.CODEC.encodeStart(ops, holder.value()).result().ifPresent(json -> collectIngredients(json, out));
        }
        return out;
    }

    private static void collectIngredients(JsonElement node, Set<Item> out) {
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                String key = entry.getKey();
                if (key.equals("result") || key.equals("output") || key.equals("type") || key.equals("group") || key.contains("fluid")) {
                    continue;
                }
                collectIngredients(entry.getValue(), out);
            }
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectIngredients(element, out));
        } else if (node.isJsonPrimitive() && node.getAsJsonPrimitive().isString()) {
            String value = node.getAsString();
            if (value.startsWith("#")) {
                Identifier tag = Identifier.tryParse(value.substring(1));
                if (tag != null) {
                    BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, tag)).forEach(holder -> out.add(holder.value()));
                }
            } else {
                Identifier id = Identifier.tryParse(value);
                if (id != null) {
                    BuiltInRegistries.ITEM.getOptional(id).filter(item -> item != Items.AIR).ifPresent(out::add);
                }
            }
        }
    }

    /**
     * FS 7: the restored peyote and ayahuasca loot tables. A young peyote plant drops only its seeds, never
     * peyote (1 peyote crafts into 4 seeds, so a peyote drop at age 0 would duplicate it without growth).
     * The vine drops its block item {@code ayahuasca_block}, never the brew {@code ayahuasca}.
     */
    static void restoredPlantLoot(GameTestHelper helper) {
        Item peyote = item(helper, "peyote");
        Item seeds = item(helper, "peyote_seeds");
        BlockState peyotePlant = block(helper, "peyote_plant").defaultBlockState();
        List<ItemStack> young = breakCrop(helper, Blocks.SAND, peyotePlant.setValue(PeyoteBlock.AGE, 0));
        helper.assertTrue(young.stream().anyMatch(stack -> stack.is(seeds)), "young peyote_plant drops peyote_seeds, dropped " + young);
        helper.assertFalse(young.stream().anyMatch(stack -> stack.is(peyote)), "young peyote_plant never drops peyote, dropped " + young);
        List<ItemStack> mature = breakCrop(helper, Blocks.SAND, peyotePlant.setValue(PeyoteBlock.AGE, PeyoteBlock.MAX_AGE));
        helper.assertTrue(mature.stream().anyMatch(stack -> stack.is(peyote)), "mature peyote_plant drops peyote, dropped " + mature);
        helper.assertTrue(mature.stream().anyMatch(stack -> stack.is(seeds)), "mature peyote_plant drops peyote_seeds, dropped " + mature);

        BlockState vine = block(helper, "ayahuasca").defaultBlockState().setValue(DrugCropBlock.AGE_3, 3);
        List<ItemStack> vineDrops = breakCrop(helper, Blocks.FARMLAND, vine);
        helper.assertTrue(vineDrops.stream().anyMatch(stack -> stack.is(item(helper, "ayahuasca_block"))),
                "mature ayahuasca drops ayahuasca_block, dropped " + vineDrops);
        helper.assertFalse(vineDrops.stream().anyMatch(stack -> stack.is(item(helper, "ayahuasca"))),
                "the ayahuasca vine never drops the brew, dropped " + vineDrops);
        helper.succeed();
    }

    /** True when a player who uses {@code item} on an empty composter raises its level (the first item always counts if its chance is above 0). */
    private static boolean composts(GameTestHelper helper, Player player, BlockPos composter, Item item) {
        helper.setBlock(composter, Blocks.COMPOSTER);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        helper.useBlock(composter, player);
        return helper.getBlockState(composter).getValue(ComposterBlock.LEVEL) > 0;
    }

    private static List<ItemStack> breakCrop(GameTestHelper helper, BlockState state) {
        return breakCrop(helper, Blocks.FARMLAND, state);
    }

    private static List<ItemStack> breakCrop(GameTestHelper helper, Block soil, BlockState state) {
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(PLANT.below(), soil);
        helper.setBlock(PLANT, state);
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
        List<ItemStack> drops = RegistryCoverageTests.collectDrops(helper);
        RegistryCoverageTests.clearArea(helper);
        return drops;
    }

    private static Item item(GameTestHelper helper, String path) {
        return BuiltInRegistries.ITEM.getOptional(OrangeSunshine.id(path))
                .orElseThrow(() -> helper.assertionException("item orangesunshine:" + path + " is not registered"));
    }

    private static Block block(GameTestHelper helper, String path) {
        return BuiltInRegistries.BLOCK.getOptional(OrangeSunshine.id(path))
                .orElseThrow(() -> helper.assertionException("block orangesunshine:" + path + " is not registered"));
    }
}
