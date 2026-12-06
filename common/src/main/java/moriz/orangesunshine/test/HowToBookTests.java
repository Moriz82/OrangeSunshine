package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.item.HowToBooks;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.item.PaperBagItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * GameTests for the how-to books of FS 12 (Plan 3 Task 15): the book stack, the dealer trades of
 * FS 10.1 levels 4 and 5, the book loot tables and their chests, and the item states of RC-1 that
 * code sets (paper bag fill, fluid container contents).
 */
final class HowToBookTests {
    static final String TITLE_AND_PAGES = "how_to_book_has_title_and_pages";
    static final String DEALER_BOOKS = "dealer_sells_how_to_books";
    static final String LOOT_TABLES = "how_to_book_loot_tables_give_the_book";
    static final String LOOT_CHESTS = "how_to_books_are_in_their_chests";
    static final String PAPER_BAG_MODEL = "paper_bag_model_data_follows_contents";
    static final String FLUID_MODEL = "fluid_containers_hold_custom_data_only_when_filled";
    static final String FLUID_SPRITE = "filled_sprites_key_on_fluid_contents";

    /** The item model condition that picks the filled sprite of a drink container ({@code PSItemModelProperties.HasFluid}). */
    static final String HAS_FLUID_PROPERTY = "orangesunshine:has_fluid";

    /** FS 10.1: the dealer level and the emerald price of each book. */
    private static final Map<String, Integer> DEALER_LEVEL = Map.ofEntries(
            Map.entry("weed", 4), Map.entry("shrooms", 4), Map.entry("cocaine", 4), Map.entry("mescaline", 4),
            Map.entry("opium", 4), Map.entry("dmt", 4), Map.entry("lsd", 4),
            Map.entry("ketamine", 5), Map.entry("meth", 5), Map.entry("pcp", 5), Map.entry("fentanyl", 5),
            Map.entry("nbome", 5), Map.entry("flakka", 5), Map.entry("two_cb", 5), Map.entry("mdma", 5));
    private static final Map<Integer, Integer> PRICE = Map.of(4, 3, 5, 5);

    private static final List<String> VILLAGE = List.of(
            "chests/village/village_shepherd", "chests/village/village_tannery", "chests/village/village_temple",
            "chests/village/village_toolsmith", "chests/village/village_weaponsmith");
    private static final List<String> DESERT = List.of("chests/village/village_desert_house");
    private static final List<String> DUNGEON = List.of("chests/simple_dungeon");
    private static final List<String> MINESHAFT = List.of("chests/abandoned_mineshaft");

    /** FS 12, column Loot: "village" is the mod's injected village pools (FS 11), "village (desert)" the desert house. */
    private static final Map<String, List<List<String>>> LOOT = Map.ofEntries(
            Map.entry("weed", List.of(VILLAGE, DUNGEON)), Map.entry("shrooms", List.of(VILLAGE, DUNGEON)),
            Map.entry("cocaine", List.of(DUNGEON, MINESHAFT)), Map.entry("mescaline", List.of(DESERT)),
            Map.entry("opium", List.of(DUNGEON, MINESHAFT)), Map.entry("dmt", List.of(DUNGEON)),
            Map.entry("lsd", List.of(DUNGEON, MINESHAFT)), Map.entry("ketamine", List.of(MINESHAFT)),
            Map.entry("meth", List.of(MINESHAFT)), Map.entry("pcp", List.of(DUNGEON)),
            Map.entry("fentanyl", List.of(MINESHAFT)), Map.entry("nbome", List.of(DUNGEON)),
            Map.entry("flakka", List.of(MINESHAFT)), Map.entry("two_cb", List.of(DUNGEON)),
            Map.entry("mdma", List.of(DUNGEON)));

    /** More than this many items in a paper bag show the overflowing sprite (the 1.20.1 predicate). */
    private static final int OVERFLOWING = 16000;

    private HowToBookTests() {
    }

    /** {@code create("lsd")}: a written book by Orange Sunshine, named by its title key, with translatable pages. */
    static void howToBookHasTitleAndPages(GameTestHelper helper) {
        ItemStack book = HowToBooks.create("lsd");
        helper.assertTrue(book.is(Items.WRITTEN_BOOK), "the book is a written book, got " + book);
        WrittenBookContent content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        helper.assertTrue(content != null, "the book has WRITTEN_BOOK_CONTENT");
        helper.assertValueEqual("book.orangesunshine.how_to.lsd.title", translationKey(book.getHoverName()), "title key of the book name");
        helper.assertValueEqual(HowToBooks.title("lsd"), content.title().raw(), "cover title");
        helper.assertValueEqual("Orange Sunshine", content.author(), "author");
        helper.assertValueEqual(0, content.generation(), "generation (original)");
        helper.assertTrue(content.pages().size() >= 2, "the book has at least 2 pages, got " + content.pages().size());
        for (int i = 0; i < content.pages().size(); i++) {
            helper.assertValueEqual("book.orangesunshine.how_to.lsd.page." + (i + 1), translationKey(content.pages().get(i).raw()),
                    "key of page " + (i + 1));
        }
        helper.succeed();
    }

    /** FS 10.1: dealer level 4 sells 7 books for 3 emeralds and a book, level 5 sells 8 books for 5 emeralds and a book. */
    static void dealerSellsHowToBooks(GameTestHelper helper) {
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(1, 2, 1));
        var table = VillagerTrades.TRADES.get(PSTradeOffers.DRUG_DEALER_PROFESSION);
        helper.assertTrue(table != null, "the dealer has a trade table");
        Set<String> expected = new TreeSet<>();
        DEALER_LEVEL.forEach((key, level) -> expected.add("level " + level + ": " + key + " for " + PRICE.get(level) + " emeralds + book"));
        Set<String> actual = new TreeSet<>();
        boolean levelFiveBook = false;
        for (int level = 1; level <= 5; level++) {
            VillagerTrades.ItemListing[] listings = table.get(level);
            if (listings == null) {
                continue;
            }
            for (VillagerTrades.ItemListing listing : listings) {
                MerchantOffer offer = listing.getOffer(helper.getLevel(), villager, helper.getLevel().getRandom());
                helper.assertTrue(offer != null, "dealer level " + level + " builds an offer");
                ItemStack result = offer.getResult();
                if (!result.is(Items.WRITTEN_BOOK)) {
                    continue;
                }
                levelFiveBook |= level == 5;
                String key = bookKey(result);
                helper.assertTrue(ItemStack.isSameItemSameComponents(result, HowToBooks.create(key)),
                        "dealer level " + level + " sells the book of HowToBooks.create(\"" + key + "\"), got " + result.getComponents());
                String cost = offer.getBaseCostA().is(Items.EMERALD) && offer.getCostB().is(Items.BOOK) && offer.getCostB().getCount() == 1
                        ? offer.getBaseCostA().getCount() + " emeralds + book"
                        : offer.getBaseCostA() + " + " + offer.getCostB();
                actual.add("level " + level + ": " + key + " for " + cost);
            }
        }
        helper.assertTrue(levelFiveBook, "the level 5 listings include a written book");
        helper.assertValueEqual(expected, actual, "the dealer's how-to book trades");
        helper.succeed();
    }

    /** Each table {@code orangesunshine:books/how_to_<key>} gives exactly {@code HowToBooks.create(key)}. */
    static void howToBookLootTablesGiveTheBook(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (String key : HowToBooks.KEYS) {
            LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(HowToBooks.lootTable(key));
            LootParams params = new LootParams.Builder(helper.getLevel())
                    .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(net.minecraft.world.phys.Vec3.ZERO))
                    .create(LootContextParamSets.CHEST);
            List<ItemStack> drops = table.getRandomItems(params);
            if (drops.size() != 1 || !ItemStack.isSameItemSameComponents(drops.get(0), HowToBooks.create(key))) {
                problems.add(HowToBooks.lootTable(key).identifier() + " gives " + drops.stream().map(ItemStack::getComponents).toList());
            }
        }
        helper.assertTrue(HowToBooks.KEYS.size() == 15, "15 books, got " + HowToBooks.KEYS);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /** FS 12 column Loot: the vanilla chest tables nest the book tables, and no other chest does. */
    static void howToBooksAreInTheirChests(GameTestHelper helper) {
        Set<String> all = new TreeSet<>();
        LOOT.values().forEach(lists -> lists.forEach(all::addAll));
        List<String> problems = new ArrayList<>();
        for (String key : HowToBooks.KEYS) {
            Identifier book = HowToBooks.lootTable(key).identifier();
            Set<String> expected = new TreeSet<>();
            LOOT.getOrDefault(key, List.of()).forEach(expected::addAll);
            Set<String> actual = new TreeSet<>();
            for (String target : all) {
                if (WorldgenLootTests.nestedTables(helper, Identifier.withDefaultNamespace(target)).contains(book)) {
                    actual.add(target);
                }
            }
            if (!expected.equals(actual)) {
                problems.add(book + " is in " + actual + ", expected " + expected);
            }
        }
        helper.assertTrue(!HowToBooks.KEYS.isEmpty(), "the mod has how-to books");
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * RC-1: the paper bag sets custom model data 1 when it holds items, 2 when it holds more than
     * {@link #OVERFLOWING}, and removes it when it is empty. The item definition selects the
     * sprite by that value.
     */
    static void paperBagModelDataFollowsContents(GameTestHelper helper) {
        ItemStack bag = new ItemStack(PSItems.PAPER_BAG);
        ItemStack contents = new ItemStack(PSItems.VOMIT);
        PaperBagItem.setContents(bag, new PaperBagItem.Contents(contents, 3));
        helper.assertValueEqual(1F, modelData(bag), "model data of a bag with 3 items");
        PaperBagItem.setContents(bag, new PaperBagItem.Contents(contents, OVERFLOWING + 1));
        helper.assertValueEqual(2F, modelData(bag), "model data of a bag over " + OVERFLOWING + " items");
        PaperBagItem.setContents(bag, new PaperBagItem.Contents(contents, 0));
        helper.assertFalse(bag.has(DataComponents.CUSTOM_MODEL_DATA), "an empty bag has no model data, got " + bag.get(DataComponents.CUSTOM_MODEL_DATA));
        helper.succeed();
    }

    /**
     * RC-1: each drink container that shows a filled sprite has {@code minecraft:custom_data}
     * only while it holds a fluid, which the item definition tests.
     */
    static void fluidContainersHoldCustomDataOnlyWhenFilled(GameTestHelper helper) {
        for (Item item : List.of(PSItems.BOTTLE, PSItems.GLASS_CHALICE, PSItems.SHOT_GLASS, PSItems.STONE_CUP, PSItems.WOODEN_MUG)) {
            ItemStack empty = new ItemStack(item);
            helper.assertFalse(empty.has(DataComponents.CUSTOM_DATA), "an empty " + item + " has no custom data");
            ItemStack filled = MutableFluidContainer.of(empty).withFluid(PSFluids.RED_GRAPES).withLevel(1).asStack();
            helper.assertTrue(!FluidContainer.of(filled).getFluid(filled).isEmpty(), "the test fills " + item + ", got " + filled);
            helper.assertTrue(filled.has(DataComponents.CUSTOM_DATA), "a filled " + item + " has custom data");
            MutableFluidContainer container = MutableFluidContainer.of(filled);
            container.drain(container.getLevel());
            ItemStack drained = container.asStack();
            helper.assertFalse(drained.has(DataComponents.CUSTOM_DATA), "a drained " + item + " has no custom data, got " + drained.get(DataComponents.CUSTOM_DATA));
        }
        helper.succeed();
    }

    /**
     * Task 15 minor M-2: the filled sprite of the five drink containers keys on the fluid the
     * container holds ({@link #HAS_FLUID_PROPERTY}, {@link FluidContainer#holdsFluid}), not on any
     * {@code minecraft:custom_data}. An empty container with unrelated custom data shows the empty
     * sprite, a filled one the filled sprite, and a drained one the empty sprite again.
     */
    static void filledSpritesKeyOnFluidContents(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (Item item : List.of(PSItems.BOTTLE, PSItems.GLASS_CHALICE, PSItems.SHOT_GLASS, PSItems.STONE_CUP, PSItems.WOODEN_MUG)) {
            String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
            String file = "assets/orangesunshine/items/" + path + ".json";
            com.google.gson.JsonObject model = RegistryCoverageTests.readModJson(file)
                    .orElseThrow(() -> helper.assertionException(file + " is missing"))
                    .getAsJsonObject().getAsJsonObject("model");
            String property = model.has("property") ? model.get("property").getAsString() : "";
            if (!model.get("type").getAsString().equals("minecraft:condition") || !property.equals(HAS_FLUID_PROPERTY)) {
                problems.add(file + " picks the filled sprite by " + property + " " + (model.has("component") ? model.get("component") : "")
                        + ", expected the condition " + HAS_FLUID_PROPERTY);
            }

            ItemStack unrelated = new ItemStack(item);
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            tag.putString("other_mod", "label");
            unrelated.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            if (FluidContainer.holdsFluid(unrelated)) {
                problems.add("an empty " + path + " with unrelated custom data counts as filled");
            }
            ItemStack filled = MutableFluidContainer.of(new ItemStack(item)).withFluid(PSFluids.RED_GRAPES).withLevel(1).asStack();
            if (!FluidContainer.holdsFluid(filled)) {
                problems.add("a " + path + " with red grape juice does not count as filled");
            }
            MutableFluidContainer drained = MutableFluidContainer.of(filled);
            drained.drain(drained.getLevel());
            if (FluidContainer.holdsFluid(drained.asStack())) {
                problems.add("a drained " + path + " counts as filled");
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    private static float modelData(ItemStack stack) {
        CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return data == null || data.floats().isEmpty() ? -1F : data.floats().get(0);
    }

    /** The book key in {@code book.orangesunshine.how_to.<key>.title} of the name, or the name. */
    private static String bookKey(ItemStack book) {
        String key = translationKey(book.getHoverName());
        return key.replaceFirst("^book\\.orangesunshine\\.how_to\\.", "").replaceFirst("\\.title$", "");
    }

    private static String translationKey(Component component) {
        return component.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : component.getString();
    }
}
