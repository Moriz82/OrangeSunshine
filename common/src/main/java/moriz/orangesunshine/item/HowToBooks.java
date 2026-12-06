package moriz.orangesunshine.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The how-to books of FS 12: vanilla written books by {@link #AUTHOR}, generation original, whose
 * name and pages are lang keys ({@code book.orangesunshine.how_to.<key>.title} and
 * {@code .page.<n>}), so translations work. A page lists steps as "inputs -> output (machine)"
 * with item names only (content rule, FS 1). The dealer sells them (FS 10.1,
 * {@code PSTradeOffers}) and chests hold them (FS 11, {@code PSGameplay.lootInjections}).
 *
 * <p>The cover title of {@link WrittenBookContent} is a raw string of at most 32 characters, too
 * short for a lang key. The book therefore carries the English {@link Book#title()} on its cover
 * and the translatable title key as its custom name (not italic), which the game shows first. The
 * loot tables {@code orangesunshine:books/how_to_<key>} build the same stack.
 */
public final class HowToBooks {
    public static final String AUTHOR = "Orange Sunshine";

    /** The chests of FS 12, column Loot. */
    public enum Chest {
        /** The village chests that hold the mod's village pools ({@code PSGameplay.VILLAGE_CHESTS}). */
        VILLAGE,
        /** The vanilla desert house chest, "village (desert)". */
        DESERT_VILLAGE,
        DUNGEON,
        MINESHAFT
    }

    /** One book: its key, English cover title, page count, the dealer level that sells it and its chests. */
    public record Book(String key, String title, int pages, int dealerLevel, Set<Chest> chests) {
    }

    /** FS 12, in table order. */
    public static final List<Book> BOOKS = List.of(
            new Book("weed", "How to Weed", 3, 4, Set.of(Chest.VILLAGE, Chest.DUNGEON)),
            new Book("shrooms", "How to Shrooms", 3, 4, Set.of(Chest.VILLAGE, Chest.DUNGEON)),
            new Book("cocaine", "How to Cocaine", 4, 4, Set.of(Chest.DUNGEON, Chest.MINESHAFT)),
            new Book("mescaline", "How to Mescaline", 3, 4, Set.of(Chest.DESERT_VILLAGE)),
            new Book("opium", "How to Opium", 5, 4, Set.of(Chest.DUNGEON, Chest.MINESHAFT)),
            new Book("dmt", "How to DMT", 6, 4, Set.of(Chest.DUNGEON)),
            new Book("lsd", "How to LSD", 8, 4, Set.of(Chest.DUNGEON, Chest.MINESHAFT)),
            new Book("ketamine", "How to Ketamine", 3, 5, Set.of(Chest.MINESHAFT)),
            new Book("meth", "How to Meth", 3, 5, Set.of(Chest.MINESHAFT)),
            new Book("pcp", "How to PCP", 3, 5, Set.of(Chest.DUNGEON)),
            new Book("fentanyl", "How to Fentanyl", 3, 5, Set.of(Chest.MINESHAFT)),
            new Book("nbome", "How to 25B-NBOMe", 3, 5, Set.of(Chest.DUNGEON)),
            new Book("flakka", "How to Flakka", 2, 5, Set.of(Chest.MINESHAFT)),
            new Book("two_cb", "How to 2C-B", 3, 5, Set.of(Chest.DUNGEON)),
            new Book("mdma", "How to MDMA", 4, 5, Set.of(Chest.DUNGEON)));

    /** The 15 keys of FS 12. */
    public static final List<String> KEYS = BOOKS.stream().map(Book::key).toList();

    private HowToBooks() {
    }

    public static Book book(String key) {
        return BOOKS.stream().filter(book -> book.key().equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no how-to book " + key));
    }

    /** The English cover title. */
    public static String title(String key) {
        return book(key).title();
    }

    public static int pages(String key) {
        return book(key).pages();
    }

    public static String titleKey(String key) {
        return "book.orangesunshine.how_to." + key + ".title";
    }

    public static String pageKey(String key, int page) {
        return "book.orangesunshine.how_to." + key + ".page." + page;
    }

    /** The loot table that gives the book. */
    public static ResourceKey<LootTable> lootTable(String key) {
        return ResourceKey.create(Registries.LOOT_TABLE, OrangeSunshine.id("books/how_to_" + key));
    }

    /** A new written book {@code key}. */
    public static ItemStack create(String key) {
        Book book = book(key);
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int page = 1; page <= book.pages(); page++) {
            pages.add(Filterable.passThrough(Component.translatable(pageKey(key, page))));
        }
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(book.title()), AUTHOR, 0, List.copyOf(pages), false));
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable(titleKey(key)).withStyle(style -> style.withItalic(false)));
        return stack;
    }
}
