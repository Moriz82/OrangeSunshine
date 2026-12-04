package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * GameTests for every crop of the mod: each mod block with an integer {@code age} property, like
 * {@link CropBlock}. A crop stands at {@link RegistryCoverageTests#TARGET} on the first support
 * it survives on. A crop needs a light level of at least 8 to survive
 * ({@link CropBlock#hasSufficientLight}), so the tests first wait until the light engine has lit
 * the test position. The tests use the same exact known-gap list as the other data-driven tests
 * ({@link KnownGaps}).
 */
final class CropTests {
    static final String GROWS_AND_DROPS = "every_crop_grows_and_drops";
    static final String BONEMEAL = "bonemeal_advances_every_crop";

    private static final String FINDINGS = "docs/playtest-findings.md, \"Machine, crop and command GameTests\"";

    /** Problems each test knows about, mapped to their finding. The lists are exact ({@link KnownGaps#finish}). */
    static final Map<String, Map<String, String>> KNOWN_GAPS = Map.of(
            GROWS_AND_DROPS, new KnownGaps.Builder()
                    .add("RC-2: no loot table (feature spec 15.9, PSGameTests.BLOCKS_WITHOUT_LOOT_TABLE)",
                            "agave_plant/loot", "ayahuasca_block/loot", "belladonna/loot", "cut_poppy/loot", "jimsonweed/loot",
                            "tomatoes/loot")
                    .add("RC-7: shears on a mature San Pedro not implemented, and its loot table never drops it (feature spec 15.2)",
                            "san_pedro_plant/produce")
                    .add("RC-19: the coca loot table drops leaves at age 1 to 3 only, but a grown coca is age 12", "coca/produce")
                    .add("RC-20: a grown hop drops cones only; its loot table drops seeds below age 11", "hop/seed")
                    .build(),
            BONEMEAL, new KnownGaps.Builder()
                    .add("RC-21: morning glory is not bonemealable (VineStemBlock extends FlowerBlock)", "morning_glory/bonemeal")
                    .build());

    /** The light level a crop needs ({@link CropBlock#hasSufficientLight}). */
    private static final int MIN_LIGHT = 8;
    /** Ticks the tests wait for the light engine to light the test position. */
    private static final int LIGHT_WAIT_TICKS = 100;
    /**
     * Breaks of each grown state until a crop has dropped its produce and seed. Loot tables drop
     * some of them by chance (a binomial count, or a {@code table_bonus} of 1 in 4).
     */
    private static final int MAX_BREAKS = 64;
    /** Bone meal uses per crop; a crop may skip a use ({@code isBonemealSuccess}). */
    private static final int BONEMEAL_TRIES = 16;

    /**
     * Crops that bone meal does not grow, with the reason. The list is exact: the bone meal test
     * fails if an entry becomes bone-mealable or is no crop.
     */
    static final Map<String, String> NOT_BONEMEALABLE = Map.of(
            "san_pedro_plant", "a cactus (SanPedroPlantBlock extends CactusBlock), and bone meal does not grow a vanilla cactus either");

    /** Supports a crop may need below it: farmland for crops, then soil, sand and stone for other plants. */
    private static final List<Block> SUPPORTS = List.of(Blocks.FARMLAND, Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.SAND, Blocks.STONE);

    private CropTests() {
    }

    /**
     * Each crop at its maximum age breaks into at least one produce item, and into at least one
     * seed when its loot table lists the seed (the crop's own item). The test breaks every state
     * at the maximum age, up to {@link #MAX_BREAKS} times, because some drops are random.
     */
    static void everyCropGrowsAndDrops(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        RegistryCoverageTests.LootWalker loot = new RegistryCoverageTests.LootWalker(helper.getLevel().getServer());
        List<TickSteps.Step> steps = new ArrayList<>();
        steps.add(new LightWait(helper, problems));
        crops().forEach(crop -> steps.add(() -> {
            checkDrops(helper, loot, crop, problems);
            return true;
        }));
        TickSteps.run(helper, steps, () -> finish(helper, GROWS_AND_DROPS, problems));
    }

    /** Bone meal raises the age of each crop at age 0, except {@link #NOT_BONEMEALABLE}. */
    static void bonemealAdvancesEveryCrop(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        Set<String> crops = crops().stream().map(Crop::name).collect(Collectors.toSet());
        NOT_BONEMEALABLE.keySet().stream().filter(name -> !crops.contains(name))
                .forEach(name -> problems.put(name + "/bonemeal", "is in CropTests.NOT_BONEMEALABLE but is no crop"));
        List<TickSteps.Step> steps = new ArrayList<>();
        steps.add(new LightWait(helper, problems));
        crops().forEach(crop -> steps.add(() -> {
            checkBonemeal(helper, crop, problems);
            return true;
        }));
        TickSteps.run(helper, steps, () -> finish(helper, BONEMEAL, problems));
    }

    private static void finish(GameTestHelper helper, String test, Map<String, String> problems) {
        RegistryCoverageTests.clearArea(helper);
        KnownGaps.finish(helper, test, KNOWN_GAPS.getOrDefault(test, Map.of()), FINDINGS, problems);
    }

    /** A mod block and its age property. */
    private record Crop(Block block, IntegerProperty age) {
        String name() {
            return BuiltInRegistries.BLOCK.getKey(block).getPath();
        }

        int maxAge() {
            return age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElseThrow();
        }

        int minAge() {
            return age.getPossibleValues().stream().mapToInt(Integer::intValue).min().orElseThrow();
        }
    }

    /** Every mod block with an integer {@code age} property, sorted by id. */
    private static List<Crop> crops() {
        List<Crop> crops = new ArrayList<>();
        for (Block block : RegistryCoverageTests.modBlocks()) {
            for (Property<?> property : block.getStateDefinition().getProperties()) {
                if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                    crops.add(new Crop(block, age));
                }
            }
        }
        return crops;
    }

    /** Waits until the test position has the light a crop needs, so a placed crop survives. */
    private static final class LightWait implements TickSteps.Step {
        private final GameTestHelper helper;
        private final Map<String, String> problems;
        private int ticks;

        LightWait(GameTestHelper helper, Map<String, String> problems) {
            this.helper = helper;
            this.problems = problems;
        }

        @Override
        public boolean tick() {
            BlockPos pos = helper.absolutePos(RegistryCoverageTests.TARGET);
            if (ticks == 0) {
                RegistryCoverageTests.clearArea(helper);
                helper.assertTrue(helper.getLevel().isPositionEntityTicking(pos),
                        "the crop position " + pos + " is not in an entity-ticking chunk; keep crops on the test origin column");
            }
            int light = helper.getLevel().getRawBrightness(pos, 0);
            if (light >= MIN_LIGHT) {
                OrangeSunshine.LOGGER.info("[crop tests] light {} at the test position after {} ticks", light, ticks);
                return true;
            }
            if (++ticks > LIGHT_WAIT_TICKS) {
                helper.fail("the test position has light " + light + " after " + LIGHT_WAIT_TICKS + " ticks, crops need " + MIN_LIGHT);
            }
            return false;
        }
    }

    /**
     * Places {@code state} at the target on the first support it survives on. Returns the support,
     * or empty if the crop survives on none.
     */
    private static Optional<Block> place(GameTestHelper helper, BlockState state) {
        RegistryCoverageTests.clearArea(helper);
        BlockPos target = RegistryCoverageTests.TARGET;
        for (Block support : SUPPORTS) {
            helper.setBlock(target.below(), support);
            if (state.canSurvive(helper.getLevel(), helper.absolutePos(target))) {
                helper.setBlock(target, state);
                return Optional.of(support);
            }
        }
        return Optional.empty();
    }

    private static void checkDrops(GameTestHelper helper, RegistryCoverageTests.LootWalker loot, Crop crop, Map<String, String> problems) {
        // Every state at the maximum age: a two-block plant drops its seeds from its top part.
        List<BlockState> grown = crop.block().getStateDefinition().getPossibleStates().stream()
                .filter(state -> state.getValue(crop.age()) == crop.maxAge())
                .toList();
        Item seed = crop.block().asItem();
        Optional<RegistryCoverageTests.LootItems> table = crop.block().getLootTable()
                .filter(loot::exists)
                .map(loot::items);
        Set<Item> produce = table.map(items -> items.items().stream().filter(item -> item != seed).collect(Collectors.toSet())).orElse(Set.of());
        boolean seedListed = seed != Items.AIR && table.isPresent() && table.get().items().contains(seed);

        Map<String, Integer> drops = new TreeMap<>();
        int rounds = 0;
        boolean placed = false;
        while (rounds < (table.isEmpty() ? 1 : MAX_BREAKS)
                && !(dropped(drops, produce, seed) && (!seedListed || drops.containsKey(name(seed))))) {
            rounds++;
            for (BlockState state : grown) {
                if (place(helper, state).isEmpty()) {
                    // The top part of a two-block plant survives only on its lower part. Its drops depend on its state alone.
                    RegistryCoverageTests.clearArea(helper);
                    helper.setBlock(RegistryCoverageTests.TARGET.below(), Blocks.FARMLAND);
                    helper.setBlock(RegistryCoverageTests.TARGET, state);
                }
                if (helper.getBlockState(RegistryCoverageTests.TARGET) != state) {
                    continue;
                }
                placed = true;
                helper.getLevel().destroyBlock(helper.absolutePos(RegistryCoverageTests.TARGET), true);
                RegistryCoverageTests.collectDrops(helper).forEach(stack -> drops.merge(name(stack.getItem()), stack.getCount(), Integer::sum));
            }
        }
        RegistryCoverageTests.clearArea(helper);
        String broken = rounds + " breaks of each of its " + grown.size() + " states at age " + crop.maxAge() + " dropped " + drops;
        if (!placed) {
            problems.put(crop.name() + "/place", "none of its states at age " + crop.maxAge() + " stays placed");
        } else if (table.isEmpty()) {
            problems.put(crop.name() + "/loot", "no loot table; " + broken);
        } else {
            if (!dropped(drops, produce, seed)) {
                problems.put(crop.name() + "/produce", broken + ", its loot table lists "
                        + table.get().items().stream().map(CropTests::name).sorted().toList());
            }
            if (seedListed && !drops.containsKey(name(seed))) {
                problems.put(crop.name() + "/seed", broken + " and no " + name(seed) + ", which its loot table lists");
            }
        }
    }

    /** True when {@code drops} hold a produce item: an item of {@code produce}, or the seed when the table lists no other item. */
    private static boolean dropped(Map<String, Integer> drops, Set<Item> produce, Item seed) {
        return produce.isEmpty() ? drops.containsKey(name(seed)) : produce.stream().anyMatch(item -> drops.containsKey(name(item)));
    }

    private static void checkBonemeal(GameTestHelper helper, Crop crop, Map<String, String> problems) {
        BlockState young = crop.block().defaultBlockState().setValue(crop.age(), crop.minAge());
        boolean exception = NOT_BONEMEALABLE.containsKey(crop.name());
        if (!(crop.block() instanceof BonemealableBlock)) {
            if (!exception) {
                problems.put(crop.name() + "/bonemeal", "is not a BonemealableBlock");
            }
            return;
        }
        if (exception) {
            problems.put(crop.name() + "/bonemeal", "is a BonemealableBlock now, remove it from CropTests.NOT_BONEMEALABLE");
        }
        if (place(helper, young).isEmpty()) {
            problems.put(crop.name() + "/place", "survives on none of " + SUPPORTS.stream().map(CropTests::name).toList());
            return;
        }
        BlockPos pos = helper.absolutePos(RegistryCoverageTests.TARGET);
        int uses = 0;
        while (uses < BONEMEAL_TRIES && helper.getBlockState(RegistryCoverageTests.TARGET) == young) {
            uses++;
            if (!BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), helper.getLevel(), pos)) {
                break;
            }
        }
        BlockState after = helper.getBlockState(RegistryCoverageTests.TARGET);
        boolean grew = after.is(crop.block()) && after.getValue(crop.age()) > crop.minAge();
        if (!grew) {
            problems.put(crop.name() + "/bonemeal", "after " + uses + " bone meal uses at age " + crop.minAge() + " the block is " + after);
        }
        RegistryCoverageTests.clearArea(helper);
    }

    private static String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
