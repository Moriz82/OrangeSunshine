package moriz.orangesunshine;

import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.item.HowToBooks;
import moriz.orangesunshine.platform.GameplayRegistryHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The mod's furnace fuel, compost chances, flammable blocks, strippable logs, villager trades
 * ({@link PSTradeOffers#registerTrades}) and loot injections ({@link #lootInjections}). {@link #bootstrap()} registers them on both loaders
 * through {@link Services#gameplay()}.
 *
 * <p>NeoForge reads fuel and compost chances only from data maps:
 * {@code neoforge/src/main/resources/data/neoforge/data_maps/item/furnace_fuels.json} and
 * {@code compostables.json}. {@code NeoForgeDataMapsTest} fails the build if those files differ
 * from {@link #FUELS} and {@link #COMPOSTABLES}. The two lists name items by id path, so that the
 * unit test can read them without the game registries.
 */
public final class PSGameplay {
    /** An item of the mod (id path) that burns in a furnace for {@code burnTicks}. */
    public record Fuel(String item, int burnTicks) {
    }

    /** An item of the mod (id path) that raises a composter's level with {@code chance}. */
    public record Compostable(String item, float chance) {
    }

    /** A block that burns, with the odds of vanilla {@code FireBlock.setFlammable}. */
    public record Flammable(Block block, int igniteOdds, int burnOdds) {
    }

    /** A log that an axe strips into {@code stripped}. */
    public record Strippable(Block log, Block stripped) {
    }

    public static final List<Fuel> FUELS = List.of(
            new Fuel("lattice", 700),
            new Fuel("smoking_pipe", 200),
            new Fuel("weed_joint", 20),
            new Fuel("peyote_joint", 20),
            new Fuel("cigar", 80),
            new Fuel("cigarette", 50),
            new Fuel("wooden_mug", 50));

    /**
     * Seeds and leaves compost like vanilla seeds and leaves (chance 0.3). Vomit is the only use
     * of the item (feature spec judgment call 12).
     */
    public static final List<Compostable> COMPOSTABLES = List.of(
            new Compostable("weed_seeds", 0.3F),
            new Compostable("tomato_leaf", 0.3F),
            new Compostable("vomit", 0.3F));

    private PSGameplay() {
    }

    /** The flammable blocks. A method, not a constant, so that reading the other lists does not load the blocks. */
    public static List<Flammable> flammables() {
        return List.of(
                new Flammable(PSBlocks.JUNIPER_LOG, 5, 5),
                new Flammable(PSBlocks.STRIPPED_JUNIPER_LOG, 5, 5),
                new Flammable(PSBlocks.JUNIPER_WOOD, 5, 5),
                new Flammable(PSBlocks.STRIPPED_JUNIPER_WOOD, 5, 5),
                new Flammable(PSBlocks.JUNIPER_LEAVES, 30, 60),
                new Flammable(PSBlocks.LATTICE, 5, 20),
                new Flammable(PSBlocks.WINE_GRAPE_LATTICE, 5, 20),
                new Flammable(PSBlocks.MORNING_GLORY_LATTICE, 5, 20));
    }

    /** The strippable logs. A method for the same reason as {@link #flammables()}. */
    public static List<Strippable> strippables() {
        return List.of(
                new Strippable(PSBlocks.JUNIPER_LOG, PSBlocks.STRIPPED_JUNIPER_LOG),
                new Strippable(PSBlocks.JUNIPER_WOOD, PSBlocks.STRIPPED_JUNIPER_WOOD));
    }

    /** The loot table {@code nested} rolls once, with the chance {@code weight}, in the built-in table {@code target}. */
    public record LootInjection(ResourceKey<LootTable> target, ResourceKey<LootTable> nested, float weight) {
    }

    /** Vanilla chest tables that the mod table of the same path ({@code orangesunshine:chests/...}) adds to. */
    public static final List<String> VILLAGE_CHESTS = List.of(
            "chests/village/village_shepherd", "chests/village/village_tannery", "chests/village/village_temple",
            "chests/village/village_toolsmith", "chests/village/village_weaponsmith");
    public static final List<String> DUNGEON_CHESTS = List.of("chests/simple_dungeon", "chests/abandoned_mineshaft");

    /** The pharmacy table (prescription drugs) and the chance that each target chest rolls it. */
    public static final ResourceKey<LootTable> PHARMACY = lootTable(OrangeSunshine.id("chests/pharmacy"));
    /** The vanilla desert house chest, FS 12 "village (desert)". */
    public static final String DESERT_HOUSE_CHEST = "chests/village/village_desert_house";
    /** The chance that a target chest rolls one how-to book table (FS 12). */
    public static final float BOOK_CHANCE = 0.05F;

    /** The rye seed that short and tall grass drop (ruling P3-R32), like the vanilla wheat seed. */
    public static final ResourceKey<LootTable> GRASS_RYE_SEED = lootTable(OrangeSunshine.id("gameplay/grass_rye_seed"));

    /**
     * The loot injections for the current config. The {@code villageChests} and {@code dungeonChests}
     * toggles remove the mod chest tables, the pharmacy rolls and the how-to books (FS 12) in those chests.
     */
    public static List<LootInjection> lootInjections(PSConfig.Balancing.Generation genConf) {
        List<LootInjection> injections = new ArrayList<>();
        if (genConf.villageChests) {
            VILLAGE_CHESTS.forEach(path -> injections.add(sameTable(path)));
            injections.add(new LootInjection(vanilla("chests/village/village_temple"), PHARMACY, 0.5F));
            books(injections, HowToBooks.Chest.VILLAGE, VILLAGE_CHESTS);
            books(injections, HowToBooks.Chest.DESERT_VILLAGE, List.of(DESERT_HOUSE_CHEST));
        }
        if (genConf.dungeonChests) {
            DUNGEON_CHESTS.forEach(path -> injections.add(sameTable(path)));
            injections.add(new LootInjection(vanilla("chests/simple_dungeon"), PHARMACY, 0.1F));
            injections.add(new LootInjection(vanilla("chests/abandoned_mineshaft"), PHARMACY, 0.1F));
            books(injections, HowToBooks.Chest.DUNGEON, List.of("chests/simple_dungeon"));
            books(injections, HowToBooks.Chest.MINESHAFT, List.of("chests/abandoned_mineshaft"));
        }
        for (Block grass : List.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS)) {
            grass.getLootTable().ifPresent(table -> injections.add(new LootInjection(table, GRASS_RYE_SEED, 0.125F)));
        }
        return injections;
    }

    /** Each how-to book of {@code chest} rolls with {@link #BOOK_CHANCE} in each of the vanilla tables {@code paths}. */
    private static void books(List<LootInjection> injections, HowToBooks.Chest chest, List<String> paths) {
        HowToBooks.BOOKS.stream().filter(book -> book.chests().contains(chest)).forEach(book -> paths.forEach(path ->
                injections.add(new LootInjection(vanilla(path), HowToBooks.lootTable(book.key()), BOOK_CHANCE))));
    }

    private static LootInjection sameTable(String path) {
        return new LootInjection(vanilla(path), lootTable(OrangeSunshine.id(path)), 1.0F);
    }

    private static ResourceKey<LootTable> vanilla(String path) {
        return lootTable(Identifier.withDefaultNamespace(path));
    }

    private static ResourceKey<LootTable> lootTable(Identifier id) {
        return ResourceKey.create(Registries.LOOT_TABLE, id);
    }

    /** Registers everything above. Call it once, after the blocks and items are registered. */
    public static void bootstrap() {
        GameplayRegistryHelper gameplay = Services.gameplay();
        FUELS.forEach(fuel -> gameplay.registerFuel(item(fuel.item()), fuel.burnTicks()));
        COMPOSTABLES.forEach(compostable -> gameplay.registerCompostable(item(compostable.item()), compostable.chance()));
        flammables().forEach(flammable -> gameplay.registerFlammable(flammable.block(), flammable.igniteOdds(), flammable.burnOdds()));
        strippables().forEach(strippable -> gameplay.registerStrippable(strippable.log(), strippable.stripped()));
        PSTradeOffers.registerTrades(gameplay);
        lootInjections(OrangeSunshine.getConfig().balancing.worldGeneration)
                .forEach(injection -> gameplay.injectLoot(injection.target(), injection.nested(), injection.weight()));
    }

    /** The registered item {@code orangesunshine:<path>}. */
    public static Item item(String path) {
        Identifier id = OrangeSunshine.id(path);
        return BuiltInRegistries.ITEM.getOptional(id)
                .orElseThrow(() -> new IllegalStateException("no item " + id));
    }
}
