package moriz.orangesunshine.test;

import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.DryingTableBlockEntity;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.item.PSItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * GameTests of the drying table's time and sky rule (feature spec 8, ruling P3-R29). Drying takes
 * {@code dryingTableTickDuration} ticks unless a recipe sets {@code cookingTime}, and it advances
 * only while the table sees the sky.
 */
final class DryingTableTests {
    static final String CONFIG_TIME = "drying_table_takes_config_time";
    static final String ROOF = "drying_table_pauses_under_roof";

    /** The drying time that {@link MachineTests} sets, so that its runs on real server ticks stay inside their limit. */
    static final int TEST_TICKS = 100;
    /** A drying time that no shipped recipe and no default has, for the config time test. */
    private static final int ODD_TICKS = 37;
    /**
     * The drying time of the roof test. It is long, so the table cannot finish while the test
     * waits for the light engine after it puts the roof on.
     */
    private static final int ROOF_TEST_TICKS = 1000;
    /** Ticks the roof test dries under the open sky, and ticks it checks that a roofed table keeps its progress. */
    private static final int STEP_TICKS = 100;
    /**
     * Ticks the tests wait for the light engine after a block change. The light engine runs on
     * another thread, and a GameTest server runs its ticks without waiting.
     */
    static final int LIGHT_WAIT_TICKS = 1000;

    private static final BlockPos TABLE = new BlockPos(0, 1, 0);
    private static final BlockPos ROOF_POS = TABLE.above();

    private DryingTableTests() {
    }

    /**
     * Runs {@code action} with {@code dryingTableTickDuration} set to {@code ticks}, then restores
     * it. A table reads the config when its recipe starts, so {@code action} starts the recipe.
     */
    static void withDryingTime(int ticks, Runnable action) {
        PSConfig.Balancing balancing = OrangeSunshine.getConfig().balancing;
        int configured = balancing.dryingTableTickDuration;
        balancing.dryingTableTickDuration = ticks;
        try {
            action.run();
        } finally {
            balancing.dryingTableTickDuration = configured;
        }
    }

    /**
     * {@code drying_table/coca_leaves} sets no {@code cookingTime}, so it takes the config time
     * that is set when the recipe starts: no output after {@code ODD_TICKS - 1} ticks, the output
     * after {@code ODD_TICKS}. The test calls the table's ticker directly.
     */
    static void dryingTableTakesConfigTime(GameTestHelper helper) {
        DryingTableBlockEntity table = place(helper);
        TickSteps.run(helper, List.<TickSteps.Step>of(new SkyWait(helper, true)), () -> {
            withDryingTime(ODD_TICKS, () -> fill(table));
            tick(helper, table, ODD_TICKS - 1);
            helper.assertTrue(table.getItem(0).isEmpty(), "the table finished before the config time of " + ODD_TICKS
                    + " ticks: " + table.getItem(0));
            tick(helper, table, 1);
            helper.assertTrue(table.getItem(0).is(PSItems.DRIED_COCA_LEAVES), "after the config time of " + ODD_TICKS
                    + " ticks the table holds " + table.getItem(0) + ", progress " + table.getDryingProgress());
            helper.succeed();
        });
    }

    /**
     * On real server ticks: a table under a stone block makes no progress. Without the stone it
     * dries, under the stone again it keeps its progress, and without the stone it finishes.
     */
    static void dryingTablePausesUnderRoof(GameTestHelper helper) {
        DryingTableBlockEntity table = place(helper);
        helper.setBlock(ROOF_POS, Blocks.STONE);
        float[] paused = new float[1];
        int[] ticks = new int[1];
        TickSteps.run(helper, List.<TickSteps.Step>of(
                new SkyWait(helper, false),
                () -> {
                    withDryingTime(ROOF_TEST_TICKS, () -> fill(table));
                    return true;
                },
                () -> {
                    helper.assertValueEqual(0F, table.getDryingProgress(), "progress under the stone after " + ticks[0] + " ticks");
                    return countTo(ticks, STEP_TICKS, () -> helper.setBlock(ROOF_POS, Blocks.AIR));
                },
                new SkyWait(helper, true),
                () -> countTo(ticks, STEP_TICKS, () -> {
                    helper.assertTrue(table.getDryingProgress() > 0, "no progress after " + STEP_TICKS + " ticks under the open sky");
                    helper.setBlock(ROOF_POS, Blocks.STONE);
                }),
                new SkyWait(helper, false),
                () -> {
                    paused[0] = table.getDryingProgress();
                    helper.assertTrue(paused[0] > 0 && paused[0] < 1 && table.getItem(0).isEmpty(), "under the stone again the progress is "
                            + paused[0] + " and the output " + table.getItem(0));
                    return true;
                },
                () -> {
                    helper.assertValueEqual(paused[0], table.getDryingProgress(), "progress under the stone again after " + ticks[0] + " ticks");
                    helper.assertTrue(table.getItem(0).isEmpty(), "the table finished under the stone: " + table.getItem(0));
                    return countTo(ticks, STEP_TICKS, () -> helper.setBlock(ROOF_POS, Blocks.AIR));
                },
                new SkyWait(helper, true),
                () -> {
                    if (table.getItem(0).is(PSItems.DRIED_COCA_LEAVES)) {
                        return true;
                    }
                    if (++ticks[0] > ROOF_TEST_TICKS) {
                        helper.fail("no output " + ticks[0] + " ticks after the stone was removed, progress "
                                + table.getDryingProgress() + " (paused at " + paused[0] + ")");
                    }
                    return false;
                }), helper::succeed);
    }

    /** Counts {@code ticks[0]} up to {@code limit}. At the limit it resets the count, runs {@code then} and returns true. */
    private static boolean countTo(int[] ticks, int limit, Runnable then) {
        if (++ticks[0] < limit) {
            return false;
        }
        ticks[0] = 0;
        then.run();
        return true;
    }

    private static DryingTableBlockEntity place(GameTestHelper helper) {
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(TABLE, PSBlocks.DRYING_TABLE);
        return helper.getBlockEntity(TABLE, DryingTableBlockEntity.class);
    }

    /** Nine coca leaves, one per input slot: the input of {@code drying_table/coca_leaves}. */
    private static void fill(DryingTableBlockEntity table) {
        for (int slot = 1; slot <= 9; slot++) {
            table.setItem(slot, new ItemStack(PSItems.COCA_LEAF));
        }
    }

    private static void tick(GameTestHelper helper, DryingTableBlockEntity table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            table.tick(helper.getLevel());
        }
    }

    /** Waits until the block above the table sees the sky ({@code sky}) or not, for the light engine. */
    private static final class SkyWait implements TickSteps.Step {
        private final GameTestHelper helper;
        private final boolean sky;
        private int ticks;

        SkyWait(GameTestHelper helper, boolean sky) {
            this.helper = helper;
            this.sky = sky;
        }

        @Override
        public boolean tick() {
            if (helper.getLevel().canSeeSky(helper.absolutePos(ROOF_POS)) == sky) {
                OrangeSunshine.LOGGER.info("[drying table tests] sky {} above the table after {} ticks", sky, ticks);
                return true;
            }
            if (++ticks > LIGHT_WAIT_TICKS) {
                helper.fail("the block above the table " + (sky ? "does not see" : "still sees") + " the sky after "
                        + LIGHT_WAIT_TICKS + " ticks");
            }
            return false;
        }
    }
}
