package moriz.orangesunshine.test;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameplay;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.config.BiomeSelector;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.mixin.LootTableAccessor;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.platform.WorldgenHelper;
import moriz.orangesunshine.platform.WorldgenHelper.BiomeFilter;
import moriz.orangesunshine.world.gen.PSWorldGen;
import moriz.orangesunshine.world.gen.TilledPatchFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * GameTests for the world generation and loot of Plan 3 Task 13 (feature spec sections 7 and 11,
 * bugs 15.2, 15.3, 15.4 and 15.8) and the village houses (ruling P3-R38).
 */
final class WorldgenLootTests {
    static final String SAN_PEDRO_LOOT = "san_pedro_loot_has_no_duplicate_pools";
    static final String JUNIPER_TAG = "juniper_tree_biome_tag_not_empty";
    static final String TILLED_PATCH = "tilled_patch_places_crops";
    static final String UNTILLED_PATCH = "untilled_patches_place_plants";
    static final String KAVA = "jungle_has_kava_patch";
    static final String PSYCH_ORE = "overworld_has_psych_ore";
    static final String TEMPLE_CHEST = "temple_chest_contains_mod_pool";
    static final String CHESTS_INJECTED = "mod_chest_tables_are_injected";
    static final String GRASS_RYE = "grass_drops_rye_seed";
    static final String INJECT_DUPLICATE = "inject_loot_rejects_duplicate";
    static final String TEMPLATE_PALETTES = "village_templates_name_registered_blocks";
    static final String VILLAGE_HOUSES = "vanilla_village_pools_have_mod_houses";

    private static final Identifier PHARMACY = OrangeSunshine.id("chests/pharmacy");
    /** Vanilla chests that also roll the pharmacy table (feature spec section 11). */
    private static final List<Identifier> PHARMACY_TARGETS = List.of(Identifier.withDefaultNamespace("chests/village/village_temple"),
            Identifier.withDefaultNamespace("chests/simple_dungeon"), Identifier.withDefaultNamespace("chests/abandoned_mineshaft"));
    private static final Identifier GRASS_RYE_TABLE = OrangeSunshine.id("gameplay/grass_rye_seed");

    /** The crops of the tilled patch features (feature spec section 11). */
    private static final List<String> TILLED_PATCH_CROPS = List.of("cannabis", "hop", "tobacco", "coffea", "coca", "salvia", "kratom");
    /** The biomes of {@code has_feature/juniper_tree} (feature spec section 11). */
    private static final List<ResourceKey<Biome>> JUNIPER_BIOMES = List.of(Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_FOREST,
            Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.MEADOW, Biomes.SAVANNA_PLATEAU);
    /** The biomes of {@code has_feature/kava_patch} (feature spec section 11, R24). */
    private static final List<ResourceKey<Biome>> KAVA_BIOMES = List.of(Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE);
    private static final ResourceKey<PlacedFeature> KAVA_PATCH = PSWorldGen.createPlacement("kava_patch_checked");
    private static final ResourceKey<PlacedFeature> PSYCH_ORE_PLACED = PSWorldGen.createPlacement("psych_ore_placed");
    /** Soils a placement test tries, in order: plants, sand plants and mushrooms in daylight. */
    private static final List<Block> SOILS = List.of(Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.PODZOL);
    /** Seeds a placement test tries before it reports that a feature places nothing. */
    private static final int SEEDS = 16;
    /** Half the side of the test ground: a random patch spreads up to 7 blocks from its origin. */
    private static final int RADIUS = 7;
    /**
     * Heights of the test ground above the test origin, one per test, so that the grounds of
     * tests that run at the same time never overlap. Other tests use only the blocks next to
     * their origin.
     */
    private static final int TILLED_HEIGHT = 40;
    private static final int UNTILLED_HEIGHT = 56;
    private static final int KAVA_HEIGHT = 72;

    private WorldgenLootTests() {
    }

    /** FS 15.3: the biome tag {@code has_feature/juniper_tree} holds the five biomes of feature spec section 11. */
    static void juniperTreeBiomeTagNotEmpty(GameTestHelper helper) {
        assertTagHolds(helper, BiomeSelector.tag("has_feature/juniper_tree"), JUNIPER_BIOMES);
        helper.succeed();
    }

    /**
     * FS 15.4: each tilled patch feature, placed on grass next to water with a fixed random
     * source, places at least one of its crop blocks, and the loader added its placed feature to
     * the plains (tag {@code has_feature/tilled_patch}).
     */
    static void tilledPatchPlacesCrops(GameTestHelper helper) {
        Registry<ConfiguredFeature<?, ?>> features = helper.getLevel().registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE);
        List<String> problems = new ArrayList<>();
        for (String crop : TILLED_PATCH_CROPS) {
            String id = crop + "_tilled_patch";
            assertBiomeHas(helper, Biomes.PLAINS, GenerationStep.Decoration.VEGETAL_DECORATION, PSWorldGen.createPlacement(id + "_checked"));
            Optional<ConfiguredFeature<?, ?>> feature = features.getOptional(OrangeSunshine.id(id));
            if (feature.isEmpty() || !(feature.get().config() instanceof TilledPatchFeature.Config config)) {
                problems.add(id + " is no loaded tilled patch feature");
                continue;
            }
            if (placedBlocks(helper, feature.get(), TILLED_HEIGHT, List.of(Blocks.GRASS_BLOCK)).stream().noneMatch(state -> state.is(config.block()))) {
                problems.add(id + " placed no " + BuiltInRegistries.BLOCK.getKey(config.block()) + " in " + SEEDS + " tries");
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * FS 15.4 ("untilled patches never spawn") and section 11: every random patch feature of the
     * mod places at least one plant on grass, sand or podzol.
     */
    static void untilledPatchesPlacePlants(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int[] patches = {0};
        helper.getLevel().registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).listElements()
                .filter(feature -> RegistryCoverageTests.isOurs(feature.key().identifier()))
                .filter(feature -> feature.value().feature() == Feature.RANDOM_PATCH)
                .forEach(feature -> {
                    patches[0]++;
                    if (placedBlocks(helper, feature.value(), UNTILLED_HEIGHT, SOILS).isEmpty()) {
                        problems.add(feature.key().identifier().getPath() + " placed nothing on " + SOILS + " in " + SEEDS + " tries each");
                    }
                });
        // Final review D M-5: the test must check something.
        helper.assertTrue(patches[0] > 0, "the mod has random patch features to check");
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Section 11 (R24): the tag {@code has_feature/kava_patch} holds the three jungle biomes, and
     * {@link PSWorldGen#addFeatures} adds the kava patch to them. The GameTest world generates
     * only plains, so the loaders leave the jungle unchanged here: the test checks the filter that
     * the mod hands to the loader. The patch places kava plants on grass. With
     * {@code balancing.worldGeneration.kava} off, {@link PSWorldGen#addFeatures} adds no kava patch.
     */
    static void jungleHasKavaPatch(GameTestHelper helper) {
        assertTagHolds(helper, BiomeSelector.tag("has_feature/kava_patch"), KAVA_BIOMES);
        Registry<Biome> biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        List<Added> kava = added(new PSConfig.Balancing.Generation()).stream().filter(entry -> entry.feature().equals(KAVA_PATCH)).toList();
        helper.assertTrue(kava.size() == 1 && kava.get(0).step() == GenerationStep.Decoration.VEGETAL_DECORATION,
                "the default config adds the kava patch once, as vegetation");
        for (ResourceKey<Biome> biome : KAVA_BIOMES) {
            helper.assertTrue(kava.get(0).filter().test(biomes.getOrThrow(biome), () -> true), "the kava patch filter selects " + biome.identifier());
        }
        helper.assertFalse(kava.get(0).filter().test(biomes.getOrThrow(Biomes.PLAINS), () -> true), "the kava patch filter leaves out the plains");

        ConfiguredFeature<?, ?> patch = helper.getLevel().registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE)
                .getOptional(OrangeSunshine.id("kava_patch"))
                .orElseThrow(() -> helper.assertionException("configured feature orangesunshine:kava_patch is not loaded"));
        helper.assertTrue(placedBlocks(helper, patch, KAVA_HEIGHT, List.of(Blocks.GRASS_BLOCK)).stream().anyMatch(state -> state.is(PSBlocks.KAVA_PLANT)),
                "the kava patch places kava_plant on grass");

        PSConfig.Balancing.Generation config = new PSConfig.Balancing.Generation();
        config.kava.enabled = false;
        helper.assertFalse(added(config).stream().anyMatch(entry -> entry.feature().equals(KAVA_PATCH)), "worldGeneration.kava false adds no kava patch");
        helper.succeed();
    }

    /** Section 11: the loader added the psych ore to the plains (like {@code plains_has_sulfur_ore}), and its toggle works. */
    static void overworldHasPsychOre(GameTestHelper helper) {
        assertBiomeHas(helper, Biomes.PLAINS, GenerationStep.Decoration.UNDERGROUND_ORES, PSYCH_ORE_PLACED);
        PSConfig.Balancing.Generation config = new PSConfig.Balancing.Generation();
        config.psychOre.enabled = false;
        helper.assertFalse(added(config).stream().anyMatch(entry -> entry.feature().equals(PSYCH_ORE_PLACED)),
                "worldGeneration.psychOre false adds no psych ore");
        helper.succeed();
    }

    /**
     * FS 15.8: the vanilla village temple chest has a pool that nests the mod's
     * {@code chests/village/village_temple} table, and one that nests {@code chests/pharmacy}.
     */
    static void templeChestContainsModPool(GameTestHelper helper) {
        Set<Identifier> nested = nestedTables(helper, Identifier.withDefaultNamespace("chests/village/village_temple"));
        helper.assertTrue(nested.contains(OrangeSunshine.id("chests/village/village_temple")),
                "minecraft:chests/village/village_temple nests orangesunshine:chests/village/village_temple, got " + nested);
        helper.assertTrue(nested.contains(PHARMACY), "minecraft:chests/village/village_temple nests orangesunshine:chests/pharmacy, got " + nested);
        helper.succeed();
    }

    /**
     * FS 15.8 and section 11: the vanilla table of the same path nests each {@code chests/*}
     * table of the mod, the pharmacy table rolls in temple, dungeon and mineshaft chests, and it
     * holds the five prescription drugs.
     */
    static void modChestTablesAreInjected(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int[] chestTables = {0};
        helper.getLevel().getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE).listElementIds()
                .map(ResourceKey::identifier)
                .filter(id -> RegistryCoverageTests.isOurs(id) && id.getPath().startsWith("chests/") && !id.equals(PHARMACY))
                .peek(id -> chestTables[0]++)
                .forEach(id -> {
                    Identifier target = Identifier.withDefaultNamespace(id.getPath());
                    if (!nestedTables(helper, target).contains(id)) {
                        problems.add(target + " does not nest " + id);
                    }
                });
        PHARMACY_TARGETS.stream().filter(target -> !nestedTables(helper, target).contains(PHARMACY))
                .forEach(target -> problems.add(target + " does not nest " + PHARMACY));
        // Final review D M-5: the nesting check must see the mod's chest tables.
        helper.assertTrue(chestTables[0] > 0, "the mod has chests/* tables besides the pharmacy");
        Set<Item> pharmacy = new RegistryCoverageTests.LootWalker(helper.getLevel().getServer())
                .items(ResourceKey.create(Registries.LOOT_TABLE, PHARMACY)).items();
        Set<Item> drugs = Set.of(PSItems.OXYCODONE, PSItems.PERC_30, PSItems.VALIUM, PSItems.XANAX, PSItems.STEROIDS);
        if (!pharmacy.equals(drugs)) {
            problems.add(PHARMACY + " drops " + pharmacy + ", expected " + drugs);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Ruling P3-R32: short and tall grass can drop {@code rye_seed}, like wheat seeds. Their
     * vanilla tables nest the mod's grass table, which drops only rye seeds, never with shears, and
     * has the same Fortune bonus as the vanilla wheat seed of short grass.
     */
    static void grassDropsRyeSeed(GameTestHelper helper) {
        for (Block grass : List.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS)) {
            Identifier table = grass.getLootTable().orElseThrow().identifier();
            helper.assertTrue(nestedTables(helper, table).contains(GRASS_RYE_TABLE), table + " nests " + GRASS_RYE_TABLE);
        }
        Set<Item> rye = new RegistryCoverageTests.LootWalker(helper.getLevel().getServer())
                .items(ResourceKey.create(Registries.LOOT_TABLE, GRASS_RYE_TABLE)).items();
        helper.assertTrue(rye.equals(Set.of(PSItems.RYE_SEED)), GRASS_RYE_TABLE + " drops only rye_seed, got " + rye);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(RegistryCoverageTests.TARGET);
        boolean dropped = false;
        for (int i = 0; i < 256 && !dropped; i++) {
            dropped = Block.getDrops(Blocks.SHORT_GRASS.defaultBlockState(), level, pos, null, null, ItemStack.EMPTY).stream()
                    .anyMatch(stack -> stack.is(PSItems.RYE_SEED));
        }
        helper.assertTrue(dropped, "short grass dropped rye_seed in 256 breaks");
        Set<JsonElement> wheatBonus = bonusFunctions(level, Blocks.SHORT_GRASS.getLootTable().orElseThrow());
        Set<JsonElement> ryeBonus = bonusFunctions(level, ResourceKey.create(Registries.LOOT_TABLE, GRASS_RYE_TABLE));
        helper.assertTrue(!wheatBonus.isEmpty() && ryeBonus.equals(wheatBonus),
                GRASS_RYE_TABLE + " has the wheat seed Fortune bonus " + wheatBonus + ", got " + ryeBonus);
        for (int i = 0; i < 64; i++) {
            List<ItemStack> sheared = Block.getDrops(Blocks.SHORT_GRASS.defaultBlockState(), level, pos, null, null, new ItemStack(Items.SHEARS));
            helper.assertFalse(sheared.stream().anyMatch(stack -> stack.is(PSItems.RYE_SEED)), "short grass cut with shears drops no rye_seed");
        }
        helper.succeed();
    }

    /**
     * {@code injectLoot} rejects a second injection of the same nested table into the same target
     * on both loaders. Without the check, NeoForge would throw on the duplicate pool name at the
     * next data load and Fabric would add the pool twice. The mod already injects the grass rye
     * seed table into short grass, so injecting it again must throw before it registers anything.
     */
    static void injectLootRejectsDuplicate(GameTestHelper helper) {
        ResourceKey<LootTable> grass = Blocks.SHORT_GRASS.getLootTable().orElseThrow();
        String message = null;
        try {
            Services.gameplay().injectLoot(grass, PSGameplay.GRASS_RYE_SEED, 0.125F);
        } catch (IllegalStateException e) {
            message = e.getMessage();
        }
        helper.assertTrue(message != null, "injectLoot accepted a second injection of " + PSGameplay.GRASS_RYE_SEED.identifier()
                + " into " + grass.identifier());
        helper.assertTrue(message.contains(PSGameplay.GRASS_RYE_SEED.identifier().toString()) && message.contains(grass.identifier().toString()),
                "the duplicate injection error names both tables, got: " + message);
        helper.succeed();
    }

    /** Every {@code minecraft:apply_bonus} function of the loaded loot table {@code key}, as JSON. */
    private static Set<JsonElement> bonusFunctions(ServerLevel level, ResourceKey<LootTable> key) {
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Set<JsonElement> found = new HashSet<>();
        collectBonusFunctions(LootTable.DIRECT_CODEC.encodeStart(ops, table).getOrThrow(), found);
        return found;
    }

    private static void collectBonusFunctions(JsonElement json, Set<JsonElement> found) {
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(child -> collectBonusFunctions(child, found));
        } else if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            JsonElement function = object.get("function");
            if (function != null && function.isJsonPrimitive() && function.getAsString().equals("minecraft:apply_bonus")) {
                found.add(object);
            }
            object.entrySet().forEach(entry -> collectBonusFunctions(entry.getValue(), found));
        }
    }

    /**
     * Ruling P3-R38: every block that a mod structure template names in its palette is registered.
     * The game loads an unknown block name as air, so the raw NBT is read, not the loaded template.
     */
    static void villageTemplatesNameRegisteredBlocks(GameTestHelper helper) {
        ResourceManager resources = helper.getLevel().getServer().getResourceManager();
        FileToIdConverter lister = new FileToIdConverter("structure", ".nbt");
        List<String> problems = new ArrayList<>();
        Map<Identifier, Resource> files = lister.listMatchingResources(resources);
        files.forEach((file, resource) -> {
            if (!RegistryCoverageTests.isOurs(file)) {
                return;
            }
            Set<String> names = new TreeSet<>();
            try (InputStream in = resource.open()) {
                CompoundTag template = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
                template.getListOrEmpty("palette").compoundStream().forEach(state -> names.add(state.getStringOr("Name", "")));
                template.getListOrEmpty("palettes").stream()
                        .flatMap(palette -> palette.asList().stream().flatMap(ListTag::compoundStream))
                        .forEach(state -> names.add(state.getStringOr("Name", "")));
            } catch (IOException e) {
                problems.add(file + " does not read: " + e);
                return;
            }
            names.stream()
                    .filter(name -> {
                        Identifier id = Identifier.tryParse(name);
                        return id == null || !BuiltInRegistries.BLOCK.containsKey(id);
                    })
                    .forEach(name -> problems.add(lister.fileToId(file) + " names unregistered block " + name));
        });
        helper.assertTrue(files.keySet().stream().anyMatch(RegistryCoverageTests::isOurs), "no structure templates in data/orangesunshine/structure");
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Ruling P3-R38: {@code MutableStructurePool} appends each mod village pool to the vanilla pool
     * of the same path, so the vanilla plains houses include every mod house, the lattice wall too.
     */
    static void vanillaVillagePoolsHaveModHouses(GameTestHelper helper) {
        Registry<StructureTemplatePool> pools = helper.getLevel().registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        List<String> problems = new ArrayList<>();
        Identifier latticeWall = OrangeSunshine.id("village/plains/houses/plains_lattice_wall_1");
        Set<Identifier> modPlains = templates(pools, OrangeSunshine.id("village/plains/houses"));
        if (!modPlains.contains(latticeWall)) {
            problems.add("orangesunshine:village/plains/houses does not name " + latticeWall + ", got " + modPlains);
        }
        pools.listElements().filter(pool -> RegistryCoverageTests.isOurs(pool.key().identifier())).forEach(pool -> {
            Identifier target = Identifier.withDefaultNamespace(pool.key().identifier().getPath());
            Set<Identifier> missing = new TreeSet<>(templates(pools, pool.key().identifier()));
            missing.removeAll(templates(pools, target));
            if (!missing.isEmpty()) {
                problems.add(target + " does not include " + missing);
            }
        });
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /** The single-template locations of the template pool {@code id}. */
    private static Set<Identifier> templates(Registry<StructureTemplatePool> pools, Identifier id) {
        Set<Identifier> locations = new TreeSet<>();
        pools.getOptional(id).ifPresent(pool -> pool.getTemplates().forEach(element -> {
            if (element.getFirst() instanceof SinglePoolElement single) {
                locations.add(single.getTemplateLocation());
            }
        }));
        return locations;
    }

    /** The loot tables that the pools of {@code table} nest by key, at any depth of their entries. */
    static Set<Identifier> nestedTables(GameTestHelper helper, Identifier table) {
        ServerLevel level = helper.getLevel();
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, table));
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Set<Identifier> nested = new HashSet<>();
        for (LootPool pool : ((LootTableAccessor) loot).orangesunshine$getPools()) {
            collectNested(LootPool.CODEC.encodeStart(ops, pool).getOrThrow(), nested);
        }
        return nested;
    }

    private static void collectNested(JsonElement node, Set<Identifier> out) {
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            if (object.has("type") && object.get("type").getAsString().equals("minecraft:loot_table")
                    && object.has("value") && object.get("value").isJsonPrimitive()) {
                out.add(Identifier.parse(object.get("value").getAsString()));
            }
            object.entrySet().forEach(entry -> collectNested(entry.getValue(), out));
        } else if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(element -> collectNested(element, out));
        }
    }

    /** One {@link WorldgenHelper#addFeature} call. */
    private record Added(BiomeFilter filter, GenerationStep.Decoration step, ResourceKey<PlacedFeature> feature) {
    }

    /** The features that {@link PSWorldGen#addFeatures} adds with {@code config}. */
    private static List<Added> added(PSConfig.Balancing.Generation config) {
        List<Added> added = new ArrayList<>();
        PSWorldGen.addFeatures(config, (filter, step, feature) -> added.add(new Added(filter, step, feature)));
        return added;
    }

    private static void assertTagHolds(GameTestHelper helper, TagKey<Biome> tag, List<ResourceKey<Biome>> biomes) {
        Registry<Biome> registry = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        List<ResourceKey<Biome>> tagged = registry.get(tag).stream()
                .flatMap(HolderSet.Named::stream)
                .flatMap(holder -> holder.unwrapKey().stream())
                .toList();
        helper.assertTrue(tagged.containsAll(biomes), "biome tag " + tag.location() + " holds " + biomes + ", got " + tagged);
    }

    private static void assertBiomeHas(GameTestHelper helper, ResourceKey<Biome> biomeKey, GenerationStep.Decoration step, ResourceKey<PlacedFeature> feature) {
        Biome biome = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getValueOrThrow(biomeKey);
        List<HolderSet<PlacedFeature>> steps = biome.getGenerationSettings().features();
        helper.assertTrue(steps.size() > step.ordinal() && steps.get(step.ordinal()).stream().anyMatch(holder -> holder.is(feature)),
                biomeKey.identifier() + " generates " + feature.identifier() + " in step " + step);
    }

    /**
     * Places {@code feature} on a flat ground of each soil, with seeds 0 to {@link #SEEDS} - 1,
     * until it places a block. The ground is {@code 2 * RADIUS + 1} blocks wide at
     * {@code height} above the test origin, with dirt below and one water block next to the
     * centre (tilled coca needs water). Returns the blocks it placed above the ground, or an
     * empty list. Clears the ground afterwards.
     */
    private static List<BlockState> placedBlocks(GameTestHelper helper, ConfiguredFeature<?, ?> feature, int height, List<Block> soils) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = helper.absolutePos(RegistryCoverageTests.TARGET).above(height);
        try {
            for (Block soil : soils) {
                for (int seed = 0; seed < SEEDS; seed++) {
                    buildGround(level, centre, soil);
                    feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), centre.above());
                    List<BlockState> placed = new ArrayList<>();
                    for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, 1, -RADIUS), centre.offset(RADIUS, 4, RADIUS))) {
                        BlockState state = level.getBlockState(pos);
                        if (!state.isAir()) {
                            placed.add(state);
                        }
                    }
                    if (!placed.isEmpty()) {
                        return placed;
                    }
                }
            }
            return List.of();
        } finally {
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -2, -RADIUS), centre.offset(RADIUS, 4, RADIUS))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void buildGround(ServerLevel level, BlockPos centre, Block soil) {
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -2, -RADIUS), centre.offset(RADIUS, 4, RADIUS))) {
            int y = pos.getY() - centre.getY();
            Block block = y > 0 ? Blocks.AIR : y == 0 ? soil : Blocks.DIRT;
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(centre.east(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /**
     * FS 15.2 and ruling P3-R41: no two pools of the San Pedro loot table have the same conditions.
     * Without shears, the planted segment (on its soil, sand) gives back the one
     * {@code san_pedro_seeds} that planted it, and every other segment (on a San Pedro, or over air
     * when the block below broke) drops {@code san_pedro}. A grown segment (age 15) also drops
     * seeds. Shears drop only the cutting ({@code san_pedro_plant}). So a planted and broken
     * seed never comes back as {@code san_pedro}, which crafts into 4 seeds.
     */
    static void sanPedroLootHasNoDuplicatePools(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block plant = PSBlocks.SAN_PEDRO_BLOCK;
        LootTable table = level.getServer().reloadableRegistries().getLootTable(plant.getLootTable().orElseThrow());
        helper.assertFalse(table == LootTable.EMPTY, "san_pedro_plant has a loot table");
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<String> conditions = new ArrayList<>();
        for (LootPool pool : ((LootTableAccessor) table).orangesunshine$getPools()) {
            JsonElement json = LootPool.CODEC.encodeStart(ops, pool).getOrThrow();
            JsonElement poolConditions = json.getAsJsonObject().get("conditions");
            conditions.add(poolConditions == null ? "[]" : poolConditions.toString());
        }
        helper.assertTrue(new HashSet<>(conditions).size() == conditions.size(),
                "the San Pedro loot pools have distinct conditions, got " + conditions);

        Item cutting = BuiltInRegistries.ITEM.getValue(OrangeSunshine.id("san_pedro_plant"));
        BlockState young = plant.defaultBlockState().setValue(CactusBlock.AGE, 0);
        BlockState grown = plant.defaultBlockState().setValue(CactusBlock.AGE, CactusBlock.MAX_AGE);
        ItemStack shears = new ItemStack(Items.SHEARS);
        try {
            List<ItemStack> planted = sanPedroDrops(helper, Blocks.SAND.defaultBlockState(), young, ItemStack.EMPTY);
            helper.assertTrue(planted.size() == 1 && planted.get(0).is(PSItems.SAN_PEDRO_SEEDS) && planted.get(0).getCount() == 1,
                    "a young San Pedro on sand drops exactly one san_pedro_seeds and no san_pedro, got " + planted);
            Set<Item> onPlant = items(sanPedroDrops(helper, young, young, ItemStack.EMPTY));
            helper.assertTrue(onPlant.equals(Set.of(PSItems.SAN_PEDRO)), "a San Pedro segment on a San Pedro drops san_pedro, got " + onPlant);
            Set<Item> popped = items(sanPedroDrops(helper, Blocks.AIR.defaultBlockState(), young, ItemStack.EMPTY));
            helper.assertTrue(popped.equals(Set.of(PSItems.SAN_PEDRO)), "a San Pedro segment over air drops san_pedro, got " + popped);
            Set<Item> grownDrops = items(sanPedroDrops(helper, young, grown, ItemStack.EMPTY));
            helper.assertTrue(grownDrops.equals(Set.of(PSItems.SAN_PEDRO, PSItems.SAN_PEDRO_SEEDS)),
                    "a grown San Pedro segment drops san_pedro and san_pedro_seeds, got " + grownDrops);
            for (BlockState below : List.of(Blocks.SAND.defaultBlockState(), young)) {
                for (BlockState state : List.of(young, grown)) {
                    Set<Item> shearDrops = items(sanPedroDrops(helper, below, state, shears));
                    helper.assertTrue(shearDrops.equals(Set.of(cutting)),
                            "a San Pedro (" + state + " on " + below + ") broken with shears drops only the cutting, got " + shearDrops);
                }
            }
        } finally {
            helper.setBlock(RegistryCoverageTests.TARGET.below(), Blocks.AIR);
        }
        helper.succeed();
    }

    /** The drops of {@code state} at {@link RegistryCoverageTests#TARGET} with {@code below} under it, broken with {@code tool}. */
    private static List<ItemStack> sanPedroDrops(GameTestHelper helper, BlockState below, BlockState state, ItemStack tool) {
        helper.setBlock(RegistryCoverageTests.TARGET.below(), below);
        return Block.getDrops(state, helper.getLevel(), helper.absolutePos(RegistryCoverageTests.TARGET), null, null, tool);
    }

    private static Set<Item> items(List<ItemStack> stacks) {
        Set<Item> items = new HashSet<>();
        stacks.forEach(stack -> items.add(stack.getItem()));
        return items;
    }
}
