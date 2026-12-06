package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.MixingTableBlockEntity;
import moriz.orangesunshine.block.entity.ProcessingMachineBlockEntity;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.recipe.MachineRecipe;
import moriz.orangesunshine.recipe.MixingTableRecipe;
import moriz.orangesunshine.recipe.PSRecipes;
import moriz.orangesunshine.screen.PSScreenHandlers;
import moriz.orangesunshine.screen.ProcessingMachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * GameTests of the fridge, the compound extractor, the compound compressor, the bunsen burner and
 * the tray (feature spec 8). Most tests call the machine's ticker directly, so they do not wait
 * for the recipe's server ticks.
 */
final class ProcessingMachineTests {
    static final String FRIDGE = "fridge_processes_bark_solution";
    static final String EXTRACTOR = "extractor_processes_weed_extract";
    static final String COMPRESSOR = "compressor_processes_lsd_bottle";
    static final String EXTRA_ITEMS = "machine_rejects_extra_items";
    static final String IDLE = "idle_machine_does_no_work";
    static final String BROKEN = "broken_machine_drops_contents";
    static final String PARKED = "parked_machine_recipes_restored";
    static final String MENUS = "processing_machine_menus_bind_to_block";
    static final String OLD_SAVE = "machine_without_block_entity_recovers";
    static final String RECIPE_CHANGE = "machine_restarts_on_recipe_change";
    static final String BUNSEN_BURNER = "bunsen_burner_processes_one_recipe";
    static final String TRAY = "tray_processes_one_recipe";
    static final String HOPPER_JAM = "hopper_fed_machines_never_jam";

    private static final BlockPos MACHINE = new BlockPos(0, 1, 0);
    /** The recipes of the three machines take 1000 ticks (the original machines' constant). */
    private static final int TICKS = PSRecipes.MACHINE_TICKS;
    /** The bunsen burner recipes take 400 ticks, the tray recipes 600 (feature spec 8). */
    private static final int BUNSEN_BURNER_TICKS = 400;
    private static final int TRAY_TICKS = 600;
    /** Ticks of the idle test: a machine that looked up a recipe every tick would mark the chunk in them. */
    private static final int IDLE_TICKS = 200;

    /**
     * The feature spec 9.2 recipes of the machines restored so far (Plan 3 Tasks 8, 9 and 11), by
     * id path, with their type. Every one must load.
     */
    private static final Map<String, RecipeType<MachineRecipe>> RESTORED = restored();

    /**
     * The feature spec 9.2 recipes of the three machines that need items a later task adds, with
     * that task. The list is exact: the test fails if one of them loads, so the later task removes
     * it here. Plan 3 Task 11 added the last of them, so none waits now.
     */
    static final Map<String, String> WAITING = Map.of();

    private ProcessingMachineTests() {
    }

    private static Map<String, RecipeType<MachineRecipe>> restored() {
        Map<String, RecipeType<MachineRecipe>> restored = new LinkedHashMap<>();
        for (String path : List.of("bark_solution_4", "dmt", "opium_bottle_1", "opium_bottle_2", "opium_bottle_3")) {
            restored.put("fridge/" + path, PSRecipes.FRIDGE_TYPE);
        }
        for (String path : List.of("ergopeptines", "ergot_alkaloids", "ergotamine", "furosemide", "mescaline",
                "mescaline_from_san_pedro", "naloxone", "nic", "psilocybin", "salvia_extract", "shade_oil", "void_paste",
                "weed_extract")) {
            restored.put("compound_extractor/" + path, PSRecipes.COMPOUND_EXTRACTOR_TYPE);
        }
        for (String path : List.of("ammonia", "codeine", "diethylamine", "ergopeptine_crystals", "fentanyl_powder",
                "ketamine_powder", "lsd_bottle", "mda", "mdma", "orangesunshine_bottle", "perc_30", "perc_30_laced",
                "pill_binder", "pma", "two_cb", "two_cb_from_rose_dust")) {
            restored.put("compound_compressor/" + path, PSRecipes.COMPOUND_COMPRESSOR_TYPE);
        }
        restored.put("bunsen_burner/black_tar", PSRecipes.BUNSEN_BURNER_TYPE);
        restored.put("bunsen_burner/shard_slurry", PSRecipes.BUNSEN_BURNER_TYPE);
        restored.put("tray/crystal_meth", PSRecipes.TRAY_TYPE);
        return restored;
    }

    /** The fridge cools bark_solution_3 into bark_solution_4 in exactly 1000 ticks. */
    static void fridgeProcessesBarkSolution(GameTestHelper helper) {
        ProcessingMachineBlockEntity fridge = place(helper, PSBlocks.FRIDGE);
        fridge.setItem(0, new ItemStack(PSItems.BARK_SOLUTION_3));
        assertProcesses(helper, fridge, PSItems.BARK_SOLUTION_4);
        helper.succeed();
    }

    /** The compound extractor turns a dried weed bud into weed extract. */
    static void extractorProcessesWeedExtract(GameTestHelper helper) {
        ProcessingMachineBlockEntity extractor = place(helper, PSBlocks.COMPOUND_EXTRACTOR);
        extractor.setItem(0, new ItemStack(PSItems.DRIED_WEED_BUD));
        assertProcesses(helper, extractor, PSItems.WEED_EXTRACT);
        helper.succeed();
    }

    /** The compound compressor takes its two ingredients from any slots (4 and 0) and leaves the rest. */
    static void compressorProcessesLsdBottle(GameTestHelper helper) {
        ProcessingMachineBlockEntity compressor = place(helper, PSBlocks.COMPOUND_COMPRESSOR);
        compressor.setItem(4, new ItemStack(PSItems.DIETHYLAMINE, 2));
        compressor.setItem(0, new ItemStack(PSItems.LYSERGIC_ACID));
        assertProcesses(helper, compressor, PSItems.LSD_BOTTLE);
        helper.assertValueEqual(1, compressor.getItem(4).getCount(), "diethylamine left in slot 4");
        helper.succeed();
    }

    /** The bunsen burner (2 inputs) turns glassmelt base in its second slot into shard slurry in exactly 400 ticks. */
    static void bunsenBurnerProcessesOneRecipe(GameTestHelper helper) {
        ProcessingMachineBlockEntity burner = place(helper, PSBlocks.BUNSEN_BURNER);
        helper.assertValueEqual(2, burner.getInputSlots(), "input slots of the bunsen burner");
        burner.setItem(1, new ItemStack(PSItems.GLASSMELT_BASE));
        assertProcesses(helper, burner, BUNSEN_BURNER_TICKS - 1, BUNSEN_BURNER_TICKS, PSItems.SHARD_SLURRY);
        helper.succeed();
    }

    /** The tray (1 input) turns shard slurry into crystal meth in exactly 600 ticks. */
    static void trayProcessesOneRecipe(GameTestHelper helper) {
        ProcessingMachineBlockEntity tray = place(helper, PSBlocks.TRAY);
        helper.assertValueEqual(1, tray.getInputSlots(), "input slots of the tray");
        tray.setItem(0, new ItemStack(PSItems.SHARD_SLURRY));
        assertProcesses(helper, tray, TRAY_TICKS - 1, TRAY_TICKS, PSItems.CRYSTAL_METH);
        helper.succeed();
    }

    /** An item that matches no ingredient blocks the recipe: no progress and no output in 1000 ticks. */
    static void machineRejectsExtraItems(GameTestHelper helper) {
        ProcessingMachineBlockEntity extractor = place(helper, PSBlocks.COMPOUND_EXTRACTOR);
        extractor.setItem(0, new ItemStack(PSItems.DRIED_WEED_BUD));
        extractor.setItem(1, new ItemStack(Items.DIRT));
        tick(helper, extractor, TICKS);
        helper.assertValueEqual(0, extractor.getProgress(), "progress with dirt in the extractor");
        helper.assertTrue(extractor.getItem(extractor.getOutputSlot()).isEmpty(), "the extractor made " + extractor.getItem(extractor.getOutputSlot()));
        helper.assertTrue(extractor.getItem(0).is(PSItems.DRIED_WEED_BUD) && extractor.getItem(1).is(Items.DIRT), "the extractor kept its inputs");
        helper.succeed();
    }

    /**
     * A machine without work (empty, or with items that match no recipe) neither changes its
     * progress nor marks its chunk for saving, so it costs no save and no recipe lookups.
     */
    static void idleMachineDoesNoWork(GameTestHelper helper) {
        ProcessingMachineBlockEntity fridge = place(helper, PSBlocks.FRIDGE);
        LevelChunk chunk = helper.getLevel().getChunkAt(helper.absolutePos(MACHINE));
        assertIdle(helper, fridge, chunk, "the empty fridge");
        fridge.setItem(0, new ItemStack(Items.DIRT));
        tick(helper, fridge, 1);
        assertIdle(helper, fridge, chunk, "the fridge with dirt");
        helper.succeed();
    }

    private static void assertIdle(GameTestHelper helper, ProcessingMachineBlockEntity machine, LevelChunk chunk, String name) {
        chunk.tryMarkSaved();
        tick(helper, machine, IDLE_TICKS);
        helper.assertFalse(chunk.isUnsaved(), name + " marked its chunk for saving");
        helper.assertValueEqual(0, machine.getProgress(), "progress of " + name);
    }

    /**
     * Progress belongs to one recipe. The fridge runs opium_bottle_1 to {@code TICKS - 1}, then the
     * input changes to the input of opium_bottle_2: that recipe starts from 0 and needs all its ticks.
     */
    static void machineRestartsOnRecipeChange(GameTestHelper helper) {
        ProcessingMachineBlockEntity fridge = place(helper, PSBlocks.FRIDGE);
        fridge.setItem(0, new ItemStack(PSItems.OPIUM_BOTTLE_0));
        tick(helper, fridge, TICKS - 1);
        helper.assertValueEqual(TICKS - 1, fridge.getProgress(), "progress of opium_bottle_1");
        fridge.setItem(0, new ItemStack(PSItems.OPIUM_BOTTLE_1));
        tick(helper, fridge, 1);
        helper.assertValueEqual(1, fridge.getProgress(), "progress one tick after the input changed to another recipe");
        helper.assertTrue(fridge.getItem(fridge.getOutputSlot()).isEmpty(),
                "the fridge finished the new recipe with the old progress: " + fridge.getItem(fridge.getOutputSlot()));
        assertProcesses(helper, fridge, TICKS - 2, TICKS, PSItems.OPIUM_BOTTLE_2);
        helper.succeed();
    }

    /**
     * Breaking a machine mid-recipe drops every input stack, its output stack and the machine,
     * nothing else: the compressor (9 inputs), the bunsen burner (2) and the tray (1).
     */
    static void brokenMachineDropsContents(GameTestHelper helper) {
        ProcessingMachineBlockEntity compressor = place(helper, PSBlocks.COMPOUND_COMPRESSOR);
        compressor.setItem(0, new ItemStack(PSItems.DIETHYLAMINE, 2));
        compressor.setItem(4, new ItemStack(PSItems.LYSERGIC_ACID, 3));
        compressor.setItem(7, new ItemStack(PSItems.DIETHYLAMINE));
        assertBreakDrops(helper, compressor, TICKS, new ItemStack(PSItems.LSD_BOTTLE), Map.of(
                name(PSItems.DIETHYLAMINE), 3,
                name(PSItems.LYSERGIC_ACID), 3));

        ProcessingMachineBlockEntity burner = place(helper, PSBlocks.BUNSEN_BURNER);
        burner.setItem(0, new ItemStack(PSItems.GLASSMELT_BASE, 2));
        burner.setItem(1, new ItemStack(PSItems.GLASSMELT_BASE, 3));
        assertBreakDrops(helper, burner, BUNSEN_BURNER_TICKS, new ItemStack(PSItems.SHARD_SLURRY), Map.of(
                name(PSItems.GLASSMELT_BASE), 5));

        ProcessingMachineBlockEntity tray = place(helper, PSBlocks.TRAY);
        tray.setItem(0, new ItemStack(PSItems.SHARD_SLURRY, 3));
        assertBreakDrops(helper, tray, TRAY_TICKS, new ItemStack(PSItems.CRYSTAL_METH), Map.of(
                name(PSItems.SHARD_SLURRY), 3));
        helper.succeed();
    }

    /**
     * Runs the machine to half of its {@code recipeTicks}, puts {@code output} in its output slot,
     * breaks it and expects exactly {@code inputs} (by item), the output and the machine's item.
     */
    private static void assertBreakDrops(GameTestHelper helper, ProcessingMachineBlockEntity machine, int recipeTicks,
            ItemStack output, Map<String, Integer> inputs) {
        Block block = machine.getBlockState().getBlock();
        String outputName = name(output.getItem());
        int outputCount = output.getCount();
        tick(helper, machine, recipeTicks / 2);
        helper.assertValueEqual(recipeTicks / 2, machine.getProgress(), "progress before the " + name(block.asItem()) + " breaks");
        machine.setItem(machine.getOutputSlot(), output);

        // GameTestHelper.destroyBlock drops nothing of the block itself; a player's break drops it.
        helper.getLevel().destroyBlock(helper.absolutePos(MACHINE), true);
        Map<String, Integer> drops = new TreeMap<>();
        AABB area = new AABB(helper.absolutePos(MACHINE)).inflate(2);
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
            drops.merge(name(entity.getItem().getItem()), entity.getItem().getCount(), Integer::sum);
            entity.discard();
        }
        Map<String, Integer> expected = new TreeMap<>(inputs);
        expected.merge(outputName, outputCount, Integer::sum);
        expected.merge(name(block.asItem()), 1, Integer::sum);
        helper.assertValueEqual(expected, drops, "drops of the broken " + name(block.asItem()));
    }

    /**
     * Every restored recipe of the three machines loads with its machine's type, and no recipe in
     * {@link #WAITING} loads yet.
     */
    static void parkedMachineRecipesRestored(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        RESTORED.forEach((path, type) -> {
            Optional<RecipeHolder<?>> holder = recipe(helper, path);
            if (holder.isEmpty()) {
                problems.add(path + " is not loaded");
            } else if (holder.get().value().getType() != type) {
                problems.add(path + " has type " + holder.get().value().getType() + ", expected " + type);
            }
        });
        WAITING.keySet().stream().filter(path -> recipe(helper, path).isPresent()).sorted().forEach(path ->
                problems.add(path + " loads now: remove it from ProcessingMachineTests.WAITING"));
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * The client menu of each machine binds to the clicked block and shows its inputs and its
     * output, each in a place of its own.
     */
    static void processingMachineMenusBindToBlock(GameTestHelper helper) {
        Map<Block, MenuType<ProcessingMachineMenu>> menus = Map.of(
                PSBlocks.FRIDGE, PSScreenHandlers.FRIDGE,
                PSBlocks.COMPOUND_EXTRACTOR, PSScreenHandlers.COMPOUND_EXTRACTOR,
                PSBlocks.COMPOUND_COMPRESSOR, PSScreenHandlers.COMPOUND_COMPRESSOR,
                PSBlocks.BUNSEN_BURNER, PSScreenHandlers.BUNSEN_BURNER,
                PSBlocks.TRAY, PSScreenHandlers.TRAY);
        menus.forEach((block, type) -> {
            ProcessingMachineBlockEntity machine = place(helper, block);
            ProcessingMachineMenu menu = PSGameTests.clientMenu(helper, type, PSScreenHandlers.BlockPosData.STREAM_CODEC,
                    new PSScreenHandlers.BlockPosData(helper.absolutePos(MACHINE)));
            String name = name(block.asItem());
            helper.assertTrue(menu.blockEntity == machine, "the " + name + " menu has the block entity");
            helper.assertValueEqual(machine.getContainerSize() + 36, menu.slots.size(), "slots of the " + name + " menu");
            helper.assertTrue(menu.getSlot(machine.getOutputSlot()).container == machine
                    && menu.getSlot(machine.getOutputSlot()).getContainerSlot() == machine.getOutputSlot(),
                    "the " + name + " menu shows the output slot after the inputs");
            Set<String> places = new HashSet<>();
            for (int slot = 0; slot < machine.getContainerSize(); slot++) {
                Slot shown = menu.getSlot(slot);
                helper.assertTrue(places.add(shown.x + "," + shown.y), "the " + name + " menu shows slot " + slot + " on another slot at " + shown.x + "," + shown.y);
            }
        });
        helper.succeed();
    }

    /**
     * A machine from a world saved before Plan 3 Tasks 8 and 9 has no block entity: the blocks had
     * none. The first access of the bunsen burner and the tray creates it, and the extractor's
     * ticker then runs on real server ticks.
     */
    static void machineWithoutBlockEntityRecovers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(MACHINE);
        for (Block block : List.of(PSBlocks.BUNSEN_BURNER, PSBlocks.TRAY)) {
            helper.setBlock(MACHINE, block);
            level.removeBlockEntity(pos);
            helper.assertTrue(level.getBlockEntity(pos) instanceof ProcessingMachineBlockEntity,
                    "the " + name(block.asItem()) + " got no block entity on access, got " + level.getBlockEntity(pos));
        }
        helper.setBlock(MACHINE, PSBlocks.COMPOUND_EXTRACTOR);
        level.removeBlockEntity(pos);
        helper.assertTrue(level.getChunkAt(pos).getBlockEntities().get(pos) == null, "the extractor has no block entity before the access");
        if (!(level.getBlockEntity(pos) instanceof ProcessingMachineBlockEntity extractor)) {
            helper.fail("the extractor got no block entity on access, got " + level.getBlockEntity(pos));
            return;
        }
        extractor.setItem(0, new ItemStack(PSItems.DRIED_WEED_BUD));
        helper.succeedWhen(() -> helper.assertTrue(extractor.getItem(extractor.getOutputSlot()).is(PSItems.WEED_EXTRACT),
                "the recovered extractor made no weed extract yet, progress " + extractor.getProgress()));
    }

    /**
     * Final review B I-2: hopper feeding never jams a machine. For every mixing table recipe and the
     * bunsen burner black_tar recipe, and for each ingredient in turn, a hopper (vanilla
     * {@link HopperBlockEntity#addItem}, one item per transfer) feeds one of each ingredient plus
     * extras of the chosen one, the machine crafts once, the hopper then overfeeds the chosen
     * ingredient by more than a stack while the others are used up, then feeds one of each other
     * ingredient. The machine must craft a second time.
     */
    static void hopperFedMachinesNeverJam(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int mixingRecipes = 0;
        for (RecipeHolder<?> holder : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof MixingTableRecipe mixing) {
                mixingRecipes++;
                for (int k = 0; k < mixing.getIngredients().size(); k++) {
                    helper.setBlock(MACHINE, Blocks.AIR);
                    helper.setBlock(MACHINE, PSBlocks.MIXING_TABLE);
                    MixingTableBlockEntity table = helper.getBlockEntity(MACHINE, MixingTableBlockEntity.class);
                    String label = holder.id().identifier() + " overfed with ingredient " + k;
                    hopperRun(table, mixing.getIngredients(), k, mixing.getResult().getItem(), MixingTableBlockEntity.OUTPUT_SLOT, problems, label,
                            () -> {
                                for (int t = 0; t < MIXING_TICKS; t++) {
                                    table.tick(helper.getLevel(), table.getBlockPos(), table.getBlockState());
                                }
                            });
                }
            }
        }
        helper.assertValueEqual(8, mixingRecipes, "mixing table recipes");
        MachineRecipe blackTar = (MachineRecipe) recipe(helper, "bunsen_burner/black_tar").orElseThrow().value();
        for (int k = 0; k < blackTar.getIngredients().size(); k++) {
            helper.setBlock(MACHINE, Blocks.AIR);
            ProcessingMachineBlockEntity burner = place(helper, PSBlocks.BUNSEN_BURNER);
            hopperRun(burner, blackTar.getIngredients(), k, blackTar.getResult().getItem(), burner.getOutputSlot(), problems,
                    "bunsen_burner/black_tar overfed with ingredient " + k, () -> tick(helper, burner, blackTar.getProcessingTime() + 5));
            helper.assertTrue(burner.getBlockState().getAnalogOutputSignal(helper.getLevel(), burner.getBlockPos(), Direction.UP) > 0,
                    "a comparator reads the filled bunsen burner (final review B m-5)");
        }
        helper.setBlock(MACHINE, Blocks.AIR);
        helper.assertTrue(problems.isEmpty(), "hopper-fed machines jammed:\n" + String.join("\n", problems));
        helper.succeed();
    }

    /** Mixing takes 72 ticks; a few more do no harm, because the inputs for a further result are missing. */
    private static final int MIXING_TICKS = 80;

    private static void hopperRun(Container machine, List<Ingredient> ingredients, int overfed, Item result, int outputSlot,
            List<String> problems, String label, Runnable process) {
        Item extra = PSGameTests.firstItem(ingredients.get(overfed));
        for (Ingredient ingredient : ingredients) {
            feed(machine, PSGameTests.firstItem(ingredient), 1);
        }
        feed(machine, extra, 3);
        process.run();
        if (machine.getItem(outputSlot).getCount() != 1 || !machine.getItem(outputSlot).is(result)) {
            problems.add(label + ": first result missing, output " + machine.getItem(outputSlot) + ", inputs " + inputs(machine, outputSlot));
            return;
        }
        feed(machine, extra, 70);
        for (int i = 0; i < ingredients.size(); i++) {
            if (i != overfed) {
                feed(machine, PSGameTests.firstItem(ingredients.get(i)), 1);
            }
        }
        process.run();
        if (machine.getItem(outputSlot).getCount() != 2) {
            problems.add(label + ": jammed, output " + machine.getItem(outputSlot) + ", inputs " + inputs(machine, outputSlot));
        }
    }

    /** Pushes {@code count} items into the machine from above, one per transfer, as a hopper does. Refused items stay out. */
    private static void feed(Container machine, Item item, int count) {
        for (int i = 0; i < count; i++) {
            HopperBlockEntity.addItem(null, machine, new ItemStack(item), Direction.UP);
        }
    }

    private static List<String> inputs(Container machine, int outputSlot) {
        List<String> inputs = new ArrayList<>();
        for (int slot = 0; slot < outputSlot; slot++) {
            inputs.add(machine.getItem(slot).toString());
        }
        return inputs;
    }

    /** Runs the machine's ticker {@code TICKS - 1} times (no output), then once more (one output, inputs used). */
    private static void assertProcesses(GameTestHelper helper, ProcessingMachineBlockEntity machine, Item result) {
        assertProcesses(helper, machine, TICKS - 1, TICKS, result);
    }

    /**
     * Runs the machine's ticker {@code before} times (no output), then once more (one output, inputs
     * used). {@code total} is the recipe's ticks, for the messages.
     */
    private static void assertProcesses(GameTestHelper helper, ProcessingMachineBlockEntity machine, int before, int total, Item result) {
        String name = name(machine.getBlockState().getBlock().asItem());
        int output = machine.getOutputSlot();
        tick(helper, machine, before);
        helper.assertTrue(machine.getItem(output).isEmpty(), "the " + name + " finished before " + total + " ticks");
        tick(helper, machine, 1);
        helper.assertTrue(machine.getItem(output).is(result) && machine.getItem(output).getCount() == 1,
                "the " + name + " output after " + total + " ticks is " + machine.getItem(output) + ", expected 1 " + name(result));
        for (int slot = 0; slot < machine.getInputSlots(); slot++) {
            ItemStack stack = machine.getItem(slot);
            helper.assertTrue(stack.isEmpty() || stack.is(PSItems.DIETHYLAMINE), "the " + name + " kept " + stack + " in slot " + slot);
        }
        helper.assertValueEqual(0, machine.getProgress(), "progress of the " + name + " after the recipe");
    }

    private static ProcessingMachineBlockEntity place(GameTestHelper helper, Block block) {
        helper.setBlock(MACHINE, block);
        return helper.getBlockEntity(MACHINE, ProcessingMachineBlockEntity.class);
    }

    private static void tick(GameTestHelper helper, ProcessingMachineBlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) {
            ProcessingMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
        }
    }

    private static Optional<RecipeHolder<?>> recipe(GameTestHelper helper, String path) {
        return helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, OrangeSunshine.id(path)));
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }
}
