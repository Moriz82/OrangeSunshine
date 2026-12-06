package moriz.orangesunshine.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import moriz.orangesunshine.item.HowToBooks;

/**
 * The content rule of feature spec section 1 for the text a player reads: the how-to books
 * (section 12) and the tooltips show no counts, temperatures, times or conditions. The test
 * reads {@code en_us.json} and the recipe JSON from the source tree, without Minecraft. The
 * working directory of the test task is {@code common/}.
 */
class ContentRuleTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path LANG = RESOURCES.resolve("assets/orangesunshine/lang/en_us.json");
    private static final Path RECIPES = RESOURCES.resolve("data/orangesunshine/recipe");
    private static final Path SOURCES = Path.of("src/main/java");

    /**
     * Lang key prefixes that {@link #playerTextContainsNoAmounts} skips: display names (an item,
     * block, fluid, entity, tag or creative tab name is a name, not an amount), operator commands,
     * death messages, config screen options, and the how-to books, which {@link #bookPagesContainNoAmounts}
     * checks with its own name list.
     */
    private static final List<String> NOT_PLAYER_TEXT = List.of("item.", "block.", "fluid.", "entity.", "tag.", "itemGroup.",
            "commands.", "death.", "gui.", "book.");

    /** A numeric format argument ({@code %d}, {@code %1$d}): the text shows a number. */
    private static final Pattern NUMBER_ARGUMENT = Pattern.compile("%(\\d+\\$)?d");
    /** A text format argument, removed before {@link #AMOUNT} because its index digit is no amount. */
    private static final Pattern TEXT_ARGUMENT = Pattern.compile("%(\\d+\\$)?s");

    /** Code in a tooltip literal that puts a number on screen: a digit, a fluid level or capacity, or a count. */
    private static final Pattern NUMBER_CODE = Pattern.compile("\\d|getLevel|getMaxCapacity|getCapacity|\\blevel\\b|count\\(\\)");

    /**
     * Tooltip literals that {@link #tooltipCodeBuildsNoNumbers} accepts, by file name and argument.
     * The paper bag lists the stack count of the one item it holds, a game count (FS 1.4) as in a
     * vanilla bundle, not a real-world amount.
     */
    private static final Set<String> ACCEPTED_LITERALS = Set.of("PaperBagItem.java: contents.count() + \" x \"");

    /** The brief's pattern of an amount, a temperature, a time or a condition. */
    private static final Pattern AMOUNT = Pattern.compile(
            "(?i)\\d|°|\\b(minutes?|hours?|seconds?|grams?|mg|ml|litres?|liters?|degrees|celsius|fahrenheit|heat to|boil|until)\\b");

    /**
     * Product names of FS 12 that are no item display name, here only the title subject
     * {@code 25B-NBOMe}. Names are not amounts, so the check removes them (and every item display
     * name, such as {@code 2C-B} or {@code PERC-30}) before it applies {@link #AMOUNT}.
     */
    private static final Set<String> PRODUCT_NAMES = Set.of("25B-NBOMe");

    /** The first page of every book: the title, then how to read a step. */
    private static final String INTRO = "Each step reads:\ninputs -> output (machine)";

    /** A step line: the deduplicated inputs, the output and the machine (FS 12 example). */
    private static final String STEP_FORMAT = "%s -> %s (%s)";

    /** Machine names of FS 1.5 by recipe type, plus {@code crafting} and {@code furnace} (FS 5). */
    private static final Map<String, String> MACHINES = Map.ofEntries(
            Map.entry("minecraft:crafting_shaped", "crafting"),
            Map.entry("minecraft:crafting_shapeless", "crafting"),
            Map.entry("minecraft:smelting", "furnace"),
            Map.entry("orangesunshine:compound_extractor", "compound extractor"),
            Map.entry("orangesunshine:compound_compressor", "compound compressor"),
            Map.entry("orangesunshine:drying", "drying table"),
            Map.entry("orangesunshine:fridge", "fridge"),
            Map.entry("orangesunshine:mixing", "mixing table"),
            Map.entry("orangesunshine:mortar_pestle_recipe", "mortar and pestle"),
            Map.entry("orangesunshine:bunsen_burner", "bunsen burner"),
            Map.entry("orangesunshine:tray", "tray"));

    /** Vanilla display names (vanilla {@code en_us.json}) of the vanilla inputs that the books name. */
    private static final Map<String, String> VANILLA_NAMES = Map.ofEntries(
            Map.entry("minecraft:water_bucket", "Water Bucket"), Map.entry("minecraft:glass_bottle", "Glass Bottle"),
            Map.entry("minecraft:iron_ingot", "Iron Ingot"), Map.entry("minecraft:sugar", "Sugar"),
            Map.entry("minecraft:ink_sac", "Ink Sac"), Map.entry("minecraft:clay_ball", "Clay Ball"),
            Map.entry("minecraft:feather", "Feather"), Map.entry("minecraft:glass_pane", "Glass Pane"),
            Map.entry("minecraft:rose_bush", "Rose Bush"), Map.entry("minecraft:milk_bucket", "Milk Bucket"),
            Map.entry("minecraft:egg", "Egg"), Map.entry("minecraft:wheat", "Wheat"),
            Map.entry("minecraft:cocoa_beans", "Cocoa Beans"), Map.entry("minecraft:bowl", "Bowl"),
            Map.entry("minecraft:paper", "Paper"), Map.entry("minecraft:potion", "Water Bottle"),
            Map.entry("minecraft:red_mushroom", "Red Mushroom"), Map.entry("minecraft:brown_mushroom", "Brown Mushroom"),
            Map.entry("minecraft:bone", "Bone"), Map.entry("#minecraft:logs", "Logs"));

    /**
     * The steps of each book: per page from page 2, the recipe files (under {@code recipe/}) in
     * the order the page lists them. Each step is a recipe of the mod's data (FS 5 and 9.2), and
     * {@link #everyBookStepIsAModRecipe} builds the expected page text from these files.
     */
    private static final Map<String, List<List<String>>> STEPS = Map.ofEntries(
            Map.entry("weed", List.of(
                    List.of("rolling_paper", "drying_table/dried_cannabis_buds", "drying_table/dried_cannabis_leaf", "joint"),
                    List.of("compound_extractor/weed_extract", "cake_bar", "hash_muffin"))),
            Map.entry("shrooms", List.of(
                    List.of("drying_table/red_shrooms", "drying_table/brown_shrooms", "drying_table/dried_red_shrooms"),
                    List.of("drying_table/dried_brown_shrooms", "compound_extractor/psilocybin"))),
            Map.entry("cocaine", List.of(
                    List.of("drying_table/coca_leaves", "coca_mulch", "cocaine_dust"),
                    List.of("cocaine_powder", "cocaine_rock", "cocaine_syringe"),
                    List.of("coke_cake"))),
            Map.entry("mescaline", List.of(
                    List.of("drying_table/dried_peyote", "compound_extractor/mescaline", "compound_extractor/mescaline_from_san_pedro"),
                    List.of("mescaline_tea", "rolling_paper", "peyote_joint"))),
            Map.entry("opium", List.of(
                    List.of("fridge/opium_bottle_1", "fridge/opium_bottle_2", "fridge/opium_bottle_3"),
                    List.of("morphine_bottle", "morphine_syringe", "opium_pipe"),
                    List.of("compound_compressor/codeine", "mortar_pestle/psych_dust", "compound_extractor/shade_oil"),
                    List.of("bunsen_burner/black_tar"))),
            Map.entry("dmt", List.of(
                    List.of("de_ionized_water", "vinegar", "sodium_hydroxide", "root_bark"),
                    List.of("bark_solution_1", "bark_solution_2"),
                    List.of("bark_solution_3", "fridge/bark_solution_4"),
                    List.of("bark_solution_5", "fridge/dmt", "5_meo_dmt"),
                    List.of("ayahuasca"))),
            Map.entry("lsd", List.of(
                    List.of("de_ionized_water", "vinegar", "ergot"),
                    List.of("compound_extractor/ergotamine", "lysergic_acid"),
                    List.of("compound_compressor/ammonia", "compound_compressor/diethylamine"),
                    List.of("compound_compressor/lsd_bottle", "orange_sunshine"),
                    List.of("compound_compressor/orangesunshine_bottle", "blotter", "blotter_sheet"),
                    List.of("lsd_blotter", "lsd_blotter_sheet"),
                    List.of("orangesunshine_blotter", "orangesunshine_blotter_sheet"))),
            Map.entry("ketamine", List.of(
                    List.of("de_ionized_water", "vinegar", "compound_compressor/ammonia"),
                    List.of("compound_compressor/ketamine_powder", "ketamine_vial"))),
            Map.entry("meth", List.of(
                    List.of("mortar_pestle/psych_dust", "mixing/glassmelt_base", "bunsen_burner/shard_slurry"),
                    List.of("tray/crystal_meth"))),
            Map.entry("pcp", List.of(
                    List.of("mortar_pestle/psych_dust", "mixing/angel_wash", "wet_joint"),
                    List.of("drying_table/angel_dust"))),
            Map.entry("fentanyl", List.of(
                    List.of("mortar_pestle/psych_dust", "compound_extractor/void_paste", "compound_compressor/fentanyl_powder"),
                    List.of("compound_compressor/pill_binder", "compound_compressor/perc_30_laced"))),
            Map.entry("nbome", List.of(
                    List.of("mortar_pestle/psych_dust", "mixing/bitter_ink", "blotter", "blotter_sheet"),
                    List.of("nbome_blotter", "nbome_blotter_sheet"))),
            Map.entry("flakka", List.of(
                    List.of("mortar_pestle/psych_dust", "fizz_grit", "drying_table/flakka_gravel"))),
            Map.entry("two_cb", List.of(
                    List.of("mortar_pestle/psych_dust", "rose_dust", "compound_compressor/two_cb_from_rose_dust", "phosphorus"),
                    List.of("compound_compressor/two_cb"))),
            Map.entry("mdma", List.of(
                    List.of("coca_mulch", "cocaine_dust", "compound_compressor/mdma"),
                    List.of("cocaine_powder", "compound_compressor/mda", "cocaine_rock"),
                    List.of("compound_compressor/pma"))));

    /** A vanilla book page holds about 14 lines of about 19 characters. */
    private static final int PAGE_LINES = 14;
    private static final int LINE_CHARS = 19;

    @Test
    void bookPagesContainNoAmounts() {
        Map<String, String> book = entries("book.orangesunshine.how_to.");
        assertTrue(book.size() >= 2 * HowToBooks.KEYS.size() && !book.isEmpty(),
                "en_us.json has a title and pages for every how-to book, got " + book.size() + " keys");
        assertEquals(Map.of(), amounts(book), "book text with an amount, temperature, time or condition");
    }

    @Test
    void tooltipsContainNoAmounts() {
        Map<String, String> tooltips = entries("tooltip.orangesunshine.");
        assertFalse(tooltips.isEmpty(), "en_us.json has tooltips");
        assertEquals(Map.of(), amounts(tooltips), "tooltips with an amount, temperature, time or condition");
    }

    /**
     * Final review B I-3, ruling P3-R62: every lang value a player reads outside names, commands,
     * death messages, config options and the books (tooltips, drink and fluid lines, messages,
     * advancements, subtitles, recipe viewer categories) holds no amount and no number argument.
     */
    @Test
    void playerTextContainsNoAmounts() {
        Map<String, String> text = new TreeMap<>();
        lang().entrySet().stream()
                .filter(entry -> NOT_PLAYER_TEXT.stream().noneMatch(prefix -> entry.getKey().startsWith(prefix)))
                .forEach(entry -> text.put(entry.getKey(), entry.getValue().getAsString()));
        assertTrue(text.containsKey("orangesunshine.alcohol.maturity.young"), "the scan reaches the drink lines");
        Map<String, String> found = new TreeMap<>(amounts(text));
        text.forEach((key, value) -> {
            if (NUMBER_ARGUMENT.matcher(value).find()) {
                found.put(key, value);
            }
        });
        assertEquals(Map.of(), found, "player text with an amount, a number argument, a temperature, a time or a condition");
    }

    /**
     * Final review B I-3: tooltip code builds no literal text with a number. The test reads every
     * main source file with tooltip code ({@code appendHoverText}, {@code appendTooltip} or a
     * screen tooltip) and checks each {@code Component.literal} argument against {@link #NUMBER_CODE}.
     */
    @Test
    void tooltipCodeBuildsNoNumbers() throws IOException {
        List<String> found = new ArrayList<>();
        int files = 0;
        try (var paths = Files.walk(SOURCES)) {
            for (Path file : paths.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                String code = Files.readString(file);
                if (!code.contains("appendHoverText(") && !code.contains("appendTooltip(") && !code.contains("TooltipForNextFrame(")) {
                    continue;
                }
                files++;
                for (String argument : literalArguments(code)) {
                    String entry = file.getFileName() + ": " + argument;
                    if (NUMBER_CODE.matcher(argument).find() && !ACCEPTED_LITERALS.contains(entry)) {
                        found.add(entry);
                    }
                }
            }
        }
        assertTrue(files >= 10, "the scan reads the tooltip code, got " + files + " files");
        assertEquals(List.of(), found, "tooltip literals that show a number");
    }

    /** The argument text of every {@code Component.literal(...)} call in {@code code}, up to its closing parenthesis. */
    private static List<String> literalArguments(String code) {
        List<String> arguments = new ArrayList<>();
        String call = "Component.literal(";
        for (int start = code.indexOf(call); start >= 0; start = code.indexOf(call, start + 1)) {
            int depth = 1;
            int i = start + call.length();
            boolean quoted = false;
            for (; i < code.length() && depth > 0; i++) {
                char c = code.charAt(i);
                if (c == '"' && code.charAt(i - 1) != '\\') {
                    quoted = !quoted;
                } else if (!quoted && c == '(') {
                    depth++;
                } else if (!quoted && c == ')') {
                    depth--;
                }
            }
            arguments.add(code.substring(start + call.length(), i - 1).strip());
        }
        return arguments;
    }

    @Test
    void fifteenBooks() {
        assertEquals(15, HowToBooks.KEYS.size());
        assertEquals(15, Set.copyOf(HowToBooks.KEYS).size(), "the keys are distinct");
        assertEquals(new TreeMap<>(STEPS).keySet(), new java.util.TreeSet<>(HowToBooks.KEYS), "the keys of FS 12");
    }

    /** Each book has a title key equal to {@link HowToBooks#title}, and exactly its pages. */
    @Test
    void everyBookHasTitleAndPages() {
        JsonObject lang = lang();
        List<String> problems = new ArrayList<>();
        for (String key : HowToBooks.KEYS) {
            String title = string(lang, HowToBooks.titleKey(key));
            if (!HowToBooks.title(key).equals(title)) {
                problems.add(HowToBooks.titleKey(key) + " is " + title + ", the book cover says " + HowToBooks.title(key));
            }
            int pages = HowToBooks.pages(key);
            for (int page = 1; page <= pages; page++) {
                if (string(lang, HowToBooks.pageKey(key, page)) == null) {
                    problems.add("no " + HowToBooks.pageKey(key, page));
                }
            }
            if (lang.has(HowToBooks.pageKey(key, pages + 1))) {
                problems.add(HowToBooks.pageKey(key, pages + 1) + " is not in the book");
            }
            if (!(title + "\n\n" + INTRO).equals(string(lang, HowToBooks.pageKey(key, 1)))) {
                problems.add(HowToBooks.pageKey(key, 1) + " is the title and the step format");
            }
        }
        assertEquals(List.of(), problems);
    }

    /**
     * Every step of every book is a recipe of the mod's data: the page text is built from the
     * recipe files of {@link #STEPS}, with the display names of {@code en_us.json}.
     */
    @Test
    void everyBookStepIsAModRecipe() {
        JsonObject lang = lang();
        Map<String, String> wrong = new TreeMap<>();
        for (Map.Entry<String, List<List<String>>> book : STEPS.entrySet()) {
            String key = book.getKey();
            assertEquals(book.getValue().size() + 1, HowToBooks.pages(key), "pages of " + key);
            for (int i = 0; i < book.getValue().size(); i++) {
                List<String> lines = book.getValue().get(i).stream().map(recipe -> step(lang, recipe)).toList();
                String expected = String.join("\n\n", lines);
                String pageKey = HowToBooks.pageKey(key, i + 2);
                if (!expected.equals(string(lang, pageKey))) {
                    wrong.put(pageKey, "expected <" + expected + "> got <" + string(lang, pageKey) + ">");
                }
            }
        }
        assertEquals(Map.of(), wrong);
    }

    /** Each page fits on a vanilla book page (estimate: word wrap at {@link #LINE_CHARS}). */
    @Test
    void everyBookPageFitsOnAPage() {
        Map<String, Integer> tooLong = new TreeMap<>();
        entries("book.orangesunshine.how_to.").forEach((key, text) -> {
            int lines = wrappedLines(text);
            if (key.contains(".page.") && lines > PAGE_LINES) {
                tooLong.put(key, lines);
            }
        });
        assertEquals(Map.of(), tooLong, "pages over " + PAGE_LINES + " lines");
    }

    /** The step line of one recipe file, as {@link #STEP_FORMAT}. */
    private static String step(JsonObject lang, String recipe) {
        Path file = RECIPES.resolve(recipe + ".json");
        assertTrue(Files.isRegularFile(file), "recipe " + file + " exists");
        JsonObject json = read(file).getAsJsonObject();
        String machine = MACHINES.get(json.get("type").getAsString());
        assertTrue(machine != null, recipe + " has a machine of FS 1.5, type " + json.get("type"));
        List<String> inputs = new ArrayList<>();
        if (json.has("key")) {
            json.getAsJsonObject("key").entrySet().forEach(entry -> ids(entry.getValue(), inputs));
        } else if (json.has("ingredients")) {
            ids(json.get("ingredients"), inputs);
        } else {
            ids(json.get("ingredient"), inputs);
        }
        JsonObject result = json.has("result") ? json.getAsJsonObject("result") : json.getAsJsonObject("output");
        LinkedHashSet<String> names = new LinkedHashSet<>();
        inputs.forEach(id -> names.add(name(lang, id)));
        return String.format(STEP_FORMAT, String.join(" + ", names), name(lang, result.get("id").getAsString()), machine);
    }

    private static void ids(JsonElement element, List<String> out) {
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(inner -> ids(inner, out));
        } else if (element.isJsonPrimitive()) {
            out.add(element.getAsString());
        } else {
            throw new AssertionError("a book step names a recipe with an ingredient the test cannot name: " + element);
        }
    }

    /** The display name of an item id: {@code en_us.json} for the mod, {@link #VANILLA_NAMES} for vanilla. */
    private static String name(JsonObject lang, String id) {
        if (id.startsWith("orangesunshine:")) {
            String path = id.substring("orangesunshine:".length());
            String name = string(lang, "item.orangesunshine." + path);
            name = name != null ? name : string(lang, "block.orangesunshine." + path);
            assertTrue(name != null, "en_us.json names " + id);
            return name;
        }
        String name = VANILLA_NAMES.get(id);
        assertTrue(name != null, "the test knows the vanilla name of " + id);
        return name;
    }

    /** Entries of {@code values} whose text, without names, matches {@link #AMOUNT}. */
    private static Map<String, String> amounts(Map<String, String> values) {
        List<String> names = names();
        Map<String, String> found = new TreeMap<>();
        values.forEach((key, value) -> {
            String text = TEXT_ARGUMENT.matcher(value).replaceAll("");
            for (String name : names) {
                text = text.replace(name, "");
            }
            if (AMOUNT.matcher(text).find()) {
                found.put(key, value);
            }
        });
        return found;
    }

    /** Every item and block display name of the mod and {@link #PRODUCT_NAMES}, longest first. */
    private static List<String> names() {
        List<String> names = new ArrayList<>(PRODUCT_NAMES);
        lang().entrySet().stream()
                .filter(entry -> entry.getKey().startsWith("item.orangesunshine.") || entry.getKey().startsWith("block.orangesunshine."))
                .filter(entry -> entry.getKey().chars().filter(c -> c == '.').count() == 2)
                .forEach(entry -> names.add(entry.getValue().getAsString()));
        names.sort(Comparator.comparingInt(String::length).reversed());
        return names;
    }

    private static int wrappedLines(String text) {
        int lines = 0;
        for (String paragraph : text.split("\n", -1)) {
            int line = 0;
            int count = 1;
            for (String word : paragraph.split(" ")) {
                int add = line == 0 ? word.length() : word.length() + 1;
                if (line > 0 && line + add > LINE_CHARS) {
                    count++;
                    line = word.length();
                } else {
                    line += add;
                }
            }
            lines += count;
        }
        return lines;
    }

    private static Map<String, String> entries(String prefix) {
        Map<String, String> entries = new TreeMap<>();
        lang().entrySet().stream().filter(entry -> entry.getKey().startsWith(prefix))
                .forEach(entry -> entries.put(entry.getKey(), entry.getValue().getAsString()));
        return entries;
    }

    private static String string(JsonObject object, String key) {
        return object.has(key) ? object.get(key).getAsString() : null;
    }

    private static JsonObject lang() {
        return read(LANG).getAsJsonObject();
    }

    private static JsonElement read(Path path) {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
