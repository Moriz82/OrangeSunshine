package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.DistilleryBlock;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.PlacedDrinksBlock;
import moriz.orangesunshine.block.entity.DryingTableBlockEntity;
import moriz.orangesunshine.block.entity.FlaskBlockEntity;
import moriz.orangesunshine.block.entity.FluidProcessingBlockEntity;
import moriz.orangesunshine.block.entity.MashTubBlockEntity;
import moriz.orangesunshine.block.entity.MixingTableBlockEntity;
import moriz.orangesunshine.block.entity.PSBlockEntities;
import moriz.orangesunshine.fluid.AlcoholicFluid;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.Processable;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.SlurryFluid;
import moriz.orangesunshine.fluid.FluidVolumes;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.fluid.container.Resovoir;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.recipe.DryingRecipe;
import moriz.orangesunshine.recipe.MashingRecipe;
import moriz.orangesunshine.recipe.MixingTableRecipe;
import moriz.orangesunshine.recipe.MortarPestleRecipe;
import moriz.orangesunshine.recipe.PSRecipes;
import moriz.orangesunshine.screen.MixingTableScreenHandler;
import moriz.orangesunshine.screen.MortarPestleScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;

import org.jetbrains.annotations.Nullable;

/**
 * GameTests that run every machine of the mod on one recipe: the custom recipe types
 * ({@link PSRecipes}) and the fluid processes ({@link Processable.ProcessType}) that the fluids
 * declare. Each test builds its cases from the registries, so a new recipe type, process or
 * machine block fails until it gets a case: the cases group the mod's blocks by their block
 * entity type, and a mod block entity type without a case and outside {@link #NOT_MACHINES} is a
 * problem. Each machine stands on the test origin column, the only column whose chunk ticks on
 * both loaders, and the cases run one after another ({@link TickSteps}). A test fails at its
 * start when the cases could need more ticks than its limit ({@link PSGameTests#MACHINE_MAX_TICKS}).
 *
 * <p>Every case uses the first recipe of its type (by id). A fluid process case uses, for each
 * fluid, the first stage it declares ({@link Processable#getProcessStages}, the stages a recipe
 * viewer shows) that the fluid accepts, preferring one step with a fluid result. A fluid that
 * refuses all its stages is a problem. A fluid process takes 30 to 100 minutes of game time
 * ({@code PSConfig} tick info), so the test skips ahead to {@link #FLUID_TICKS_LEFT} ticks before
 * the end of each step with {@link FluidProcessingBlockEntity#setTimeProcessed}. Before the first
 * skip it checks that the machine needs the time the stage declares ({@code /duration}). The
 * process itself (the tick that completes it and what it changes) runs unchanged. The alcohol fluids
 * declare MATURE stages that the barrel refuses (RC-16); each such stage also runs from full
 * fermentation ({@code /fermented}), so every barrel has a case that must pass.
 *
 * <p>The tests collect problems like {@link RegistryCoverageTests} and use the same exact
 * known-gap list ({@link KnownGaps}). Each check has its own key suffix, so a known gap of one
 * check does not hide a new problem of another: a run that throws is {@code /threw}, and a
 * machine that disappears is {@code /gone}.
 */
final class MachineTests {
    static final String PROCESS = "every_machine_processes_one_recipe";
    static final String HOPPER = "machine_hopper_round_trip_conserves_items";
    static final String SAVE_LOAD = "machine_save_load_mid_process";

    private static final String FINDINGS = "docs/playtest-findings.md, \"Machine, crop and command GameTests\"";

    private static final String RC_18 = "RC-18: slurry never hardens into dirt (SlurryFluid.process makes 1 / 4000 = 0 dirt)";

    /** Problems each test knows about, mapped to their finding. The lists are exact ({@link KnownGaps#finish}). */
    static final Map<String, Map<String, String>> KNOWN_GAPS = Map.of(
            PROCESS, new KnownGaps.Builder()
                    .add("RC-10: the drying table ignores the recipe's cookingTime (done in 20 ticks)",
                            "drying/drying_table/time")
                    .add("RC-16: the distillery refuses every DISTILL stage that the alcohol fluids declare (fermentation below 2)",
                            keys("distill/distillery/", "/stages", "agave", "apple", "banana", "corn", "honey", "juniper", "milk",
                                    "pineapple", "potato", "red_grapes", "rice", "sugar_cane", "tomato", "wheat", "wheat_hop"))
                    .add("RC-16: the barrel refuses every MATURE stage that the alcohol fluids declare (fermentation below 2)",
                            keys("mature/acacia_barrel/", "/stages", "agave", "apple", "banana", "corn", "honey", "juniper", "milk",
                                    "pineapple", "potato", "red_grapes", "rice", "sugar_cane", "wheat"))
                    .add("RC-17: the declared acetification stage resets fermentation to 0, but the mash tub keeps 2",
                            keys("ferment/mash_tub/", "/output", "apple", "corn", "honey", "juniper", "pineapple", "red_grapes", "rice",
                                    "sugar_cane", "wheat_hop"))
                    .add("RC-17: the declared acetification stage takes ticksPerFermentation, but the mash tub needs ticksUntilAcetification"
                                    + " once fermentation is full",
                            keys("ferment/mash_tub/", "/duration", "apple", "corn", "honey", "juniper", "pineapple", "red_grapes", "rice",
                                    "sugar_cane"))
                    .add(RC_18, "ferment/mash_tub/slurry/output", "mature/acacia_barrel/slurry/output")
                    .build(),
            HOPPER, new KnownGaps.Builder()
                    .add("RC-11: a hopper above the drying table fills its output slot, so the inputs never dry",
                            "drying/drying_table/hopper/delivery")
                    .add("RC-12: a hopper below the machine pulls the unprocessed input",
                            "mortar_pestle_recipe/mortar_pestle/hopper/delivery", "mixing/mixing_table/hopper/delivery")
                    .add("RC-14: the mash tub refuses solid ingredients from a hopper", "mashing/mash_tub/hopper/delivery")
                    .build(),
            SAVE_LOAD, new KnownGaps.Builder()
                    .add("RC-15: the mash tub does not save its stew, so a reload mid-stew never finishes it",
                            "mashing/mash_tub/resume")
                    .build());

    /** The machine, on the test origin column. A hopper test puts one hopper above it and one below it. */
    private static final BlockPos MACHINE = new BlockPos(0, 2, 0);
    private static final BlockPos ABOVE = MACHINE.above();
    private static final BlockPos BELOW = MACHINE.below();

    /** Ticks a fluid process step keeps after the test skips ahead. */
    private static final int FLUID_TICKS_LEFT = 20;
    /** Buckets of fluid a fluid case puts in the tank: slurry hardens only from 4 buckets on ({@link SlurryFluid#FLUID_PER_DIRT}). */
    private static final int FLUID_BUCKETS = SlurryFluid.FLUID_PER_DIRT / FluidVolumes.BUCKET;
    /** Ticks a hopper waits between two transfers ({@code HopperBlockEntity.MOVE_ITEM_SPEED}). */
    private static final int HOPPER_TICKS_PER_ITEM = 8;
    /** The mortar and pestle and the mixing table work for 72 ticks ({@code maxProgress}); their recipes declare no time. */
    private static final int SLOT_MACHINE_TICKS = 72;
    /**
     * The mash tub stew steps every 30 ticks of game time and starts 2 to 5 steps below 0
     * ({@code MashTubBlockEntity.Stew}). A mashing recipe declares its stew time in steps.
     */
    private static final int STEW_STEP_TICKS = 30;
    private static final int STEW_START_STEPS = 5;

    /** The block entity type of the machines that process each recipe type of the mod. */
    private static final Map<RecipeType<?>, BlockEntityType<?>> RECIPE_MACHINES = Map.of(
            PSRecipes.DRYING_TYPE, PSBlockEntities.DRYING_TABLE,
            PSRecipes.MORTAR_PESTLE_TYPE, PSBlockEntities.MORTAR_PESTLE_BLOCK_ENTITY,
            PSRecipes.MIXING_TABLE_TYPE, PSBlockEntities.MIXING_TABLE_BLOCK_ENTITY,
            PSRecipes.MASHING_TYPE, PSBlockEntities.MASH_TUB);

    /** The block entity type of the machines that run each fluid process. */
    private static final Map<Processable.ProcessType, BlockEntityType<?>> PROCESS_MACHINES = Map.of(
            Processable.ProcessType.MATURE, PSBlockEntities.BARREL,
            Processable.ProcessType.DISTILL, PSBlockEntities.DISTILLERY,
            Processable.ProcessType.FERMENT, PSBlockEntities.MASH_TUB);

    /**
     * The mod's block entity types that are not machines, by id path, with the reason. Every other
     * mod block entity type needs a case ({@link #RECIPE_MACHINES}, {@link #PROCESS_MACHINES}). The
     * list is exact: a listed type that gets a case or is no longer registered is a problem.
     */
    private static final Map<String, String> NOT_MACHINES = Map.of(
            "wooden_vat_edge", "edge part of the 3x3 mash tub: it points to the centre block, which the mash tub cases run",
            "flask", "holds a fluid and processes nothing; the distillery cases pour into it",
            "bottle_rack", "stores bottles",
            "placed_drink", "holds drinks placed on a block",
            "peyote", "a crop: CropTests grows it",
            "rift_jar", "stores a reality rift");

    private MachineTests() {
    }

    /**
     * Every machine block processes the first recipe of each recipe type and the first stage of
     * each fluid process it runs: the test inserts the inputs (items through the machine's
     * {@link Container}, fluids through its tank) and ticks until the output is there, for at
     * most twice the recipe time.
     */
    static void everyMachineProcessesOneRecipe(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        List<ProcessRun> runs = cases(helper, problems).stream().map(c -> new ProcessRun(helper, c, problems)).toList();
        checkTickBudget(helper, PROCESS, runs);
        TickSteps.run(helper, runs, () -> finish(helper, PROCESS, problems));
    }

    /**
     * A hopper above each machine block inserts the inputs of its first case, and a hopper below
     * extracts. The bottom hopper must end up with the outputs ({@code /hopper/delivery}). Every
     * machine must also conserve the items ({@code /hopper/count}): the hoppers, the machine and
     * the dropped items together hold as many items as the outputs if the recipe ran, and as the
     * inputs if it did not.
     */
    static void machineHopperRoundTripConservesItems(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        List<HopperRun> runs = firstCasePerBlock(cases(helper, new TreeMap<>())).stream()
                .map(c -> new HopperRun(helper, c, problems)).toList();
        checkTickBudget(helper, HOPPER, runs);
        TickSteps.run(helper, runs, () -> finish(helper, HOPPER, problems));
    }

    /**
     * Each machine block runs its first case once without interruption, then again: in the middle
     * of the process (its progress differs from a fresh machine's) the test saves the block entity
     * ({@code saveWithFullMetadata}) and loads it into a new one ({@code loadStatic}). The
     * progress and the inventory must be equal, and the loaded block entity, put back into the
     * level like after a chunk reload, must finish in the remaining time with exactly what the
     * uninterrupted run ended with. The mash tub's solid contents and the placed drinks also
     * survive a save and load.
     */
    static void machineSaveLoadMidProcess(GameTestHelper helper) {
        KnownGaps.start();
        Map<String, String> problems = new TreeMap<>();
        List<SaveLoadRun> runs = firstCasePerBlock(cases(helper, new TreeMap<>())).stream()
                .map(c -> new SaveLoadRun(helper, c, problems)).toList();
        checkTickBudget(helper, SAVE_LOAD, runs);
        // The two storage checks run in the tick the last case finishes, so they need no ticks.
        List<TickSteps.Step> steps = new ArrayList<>(runs);
        steps.add(() -> {
            mashTubSolidsSurviveSaveLoad(helper, problems);
            return true;
        });
        steps.add(() -> {
            placedDrinksSurviveSaveLoad(helper, problems);
            return true;
        });
        TickSteps.run(helper, steps, () -> finish(helper, SAVE_LOAD, problems));
    }

    /**
     * Fails the test at its start when its runs could need more ticks than its limit. Without this
     * check, cases that overflow the limit end in a bare GameTest timeout, without a problem list
     * or a known-gap record. A run's need is the most ticks it waits ({@link Run#maxTicks}).
     */
    private static void checkTickBudget(GameTestHelper helper, String test, List<? extends Run> runs) {
        int total = runs.stream().mapToInt(Run::maxTicks).sum();
        OrangeSunshine.LOGGER.info("[{}] {} runs need at most {} of {} ticks", test, runs.size(), total, PSGameTests.MACHINE_MAX_TICKS);
        if (total >= PSGameTests.MACHINE_MAX_TICKS) {
            throw helper.assertionException("the " + runs.size() + " runs need up to " + total + " ticks, but the test has "
                    + PSGameTests.MACHINE_MAX_TICKS + " (PSGameTests.MACHINE_MAX_TICKS); raise the limit or shorten the cases: "
                    + runs.stream().sorted(Comparator.comparingInt(Run::maxTicks).reversed())
                            .map(run -> run.c.key + " " + run.maxTicks()).collect(Collectors.joining(", ")));
        }
    }

    private static void finish(GameTestHelper helper, String test, Map<String, String> problems) {
        RegistryCoverageTests.clearArea(helper);
        KnownGaps.finish(helper, test, KNOWN_GAPS.getOrDefault(test, Map.of()), FINDINGS, problems);
    }

    // Cases

    /**
     * The cases of every recipe type and fluid process of the mod, keyed
     * {@code <type>/<block>[/<fluid>]}. A type without a machine is a problem, and so is a mod
     * block entity type without a case ({@link #uncoveredMachines}).
     */
    private static List<Case> cases(GameTestHelper helper, Map<String, String> problems) {
        Map<BlockEntityType<?>, List<Block>> machines = machineBlocks();
        uncoveredMachines(machines, problems);
        List<Case> cases = new ArrayList<>();

        List<RecipeType<?>> recipeTypes = BuiltInRegistries.RECIPE_TYPE.stream()
                .filter(type -> RegistryCoverageTests.isOurs(BuiltInRegistries.RECIPE_TYPE.getKey(type)))
                .sorted(Comparator.comparing(type -> BuiltInRegistries.RECIPE_TYPE.getKey(type)))
                .toList();
        for (RecipeType<?> type : recipeTypes) {
            String name = BuiltInRegistries.RECIPE_TYPE.getKey(type).getPath();
            BlockEntityType<?> machine = RECIPE_MACHINES.get(type);
            if (machine == null) {
                problems.put(name + "/machine", "no machine case in MachineTests.RECIPE_MACHINES: add the machine that processes it");
                continue;
            }
            List<Block> blocks = machines.getOrDefault(machine, List.of());
            Optional<RecipeHolder<?>> first = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                    .filter(holder -> holder.value().getType() == type)
                    .min(Comparator.comparing(holder -> holder.id().identifier()));
            if (blocks.isEmpty()) {
                problems.put(name + "/machine", "no block of the mod has a " + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(machine) + " block entity");
            } else if (first.isEmpty()) {
                problems.put(name + "/recipe", "no recipe of this type loaded");
            } else {
                blocks.forEach(block -> cases.add(recipeCase(name + "/" + path(block), block, first.get())));
            }
        }

        for (Processable.ProcessType type : Processable.ProcessType.values()) {
            String name = type.name().toLowerCase(Locale.ROOT);
            Map<SimpleFluid, List<Stage>> declared = declaredStages(type);
            if (declared.isEmpty()) {
                continue;
            }
            BlockEntityType<?> machine = PROCESS_MACHINES.get(type);
            List<Block> blocks = machine == null ? List.of() : machines.getOrDefault(machine, List.of());
            if (blocks.isEmpty()) {
                problems.put(name + "/machine", "the fluids " + declared.keySet().stream().map(fluid -> fluid.getId().getPath()).toList()
                        + " declare " + type + " stages, but no machine case runs them (MachineTests.PROCESS_MACHINES)");
                continue;
            }
            // Every fluid in the first machine block, with the first stage of the best rank.
            List<FluidCase> chosen = new ArrayList<>();
            declared.forEach((fluid, stages) -> {
                String key = name + "/" + path(blocks.get(0)) + "/" + fluid.getId().getPath();
                FluidCase best = bestCase(name, blocks.get(0), type, stages);
                if (best.accepted()) {
                    chosen.add(best);
                } else {
                    problems.put(key + "/stages", "the fluid refuses all " + stages.size() + " " + type
                            + " stages it declares (Processable.getProcessingTime returns UNCONVERTABLE); the first starts from "
                            + MutableFluidContainer.of(stages.get(0).input()).getAttributes() + " and ends at "
                            + MutableFluidContainer.of(stages.get(0).expected()).getAttributes());
                    if (type == Processable.ProcessType.MATURE && fluid instanceof AlcoholicFluid) {
                        FluidCase fermented = bestCase(name, blocks.get(0), type, stages.stream().map(MachineTests::fermented).toList());
                        if (fermented.accepted()) {
                            chosen.add(fermented);
                        } else {
                            problems.put(key + "/fermented/stages", "the fluid refuses all " + stages.size() + " " + type
                                    + " stages it declares, also from full fermentation");
                        }
                    }
                }
            });
            cases.addAll(chosen);
            // Each other machine block of the type runs the best of those stages.
            chosen.stream().min(Comparator.comparingInt(MachineTests::rank)).ifPresent(best ->
                    blocks.subList(1, blocks.size()).forEach(block -> cases.add(new FluidCase(
                            caseKey(name, block, best.stage), block, type, best.stage))));
        }
        return cases;
    }

    /** The case of the best rank ({@link #rank}) among {@code stages} in {@code block}. */
    private static FluidCase bestCase(String type, Block block, Processable.ProcessType process, List<Stage> stages) {
        return stages.stream()
                .map(stage -> new FluidCase(caseKey(type, block, stage), block, process, stage))
                .min(Comparator.comparingInt(MachineTests::rank))
                .orElseThrow();
    }

    /** {@code <type>/<block>/<fluid>[<variant>]}. */
    private static String caseKey(String type, Block block, Stage stage) {
        return type + "/" + path(block) + "/" + stage.fluid().getId().getPath() + stage.variant();
    }

    /**
     * The mod's blocks grouped by the type of the block entity they create. A block entity class
     * that extends a machine's class has its own type, so it gets no case by accident.
     */
    private static Map<BlockEntityType<?>, List<Block>> machineBlocks() {
        Map<BlockEntityType<?>, List<Block>> blocks = new HashMap<>();
        for (Block block : RegistryCoverageTests.modBlocks()) {
            if (block instanceof EntityBlock entityBlock) {
                BlockEntity blockEntity = entityBlock.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
                if (blockEntity != null) {
                    blocks.computeIfAbsent(blockEntity.getType(), type -> new ArrayList<>()).add(block);
                }
            }
        }
        return blocks;
    }

    /**
     * Every mod block entity type that the mod's blocks create needs a case, unless
     * {@link #NOT_MACHINES} lists it ({@code <type>/case}). The list is exact
     * ({@code <type>/not_machine}).
     */
    private static void uncoveredMachines(Map<BlockEntityType<?>, List<Block>> machines, Map<String, String> problems) {
        Set<BlockEntityType<?>> covered = new HashSet<>(RECIPE_MACHINES.values());
        covered.addAll(PROCESS_MACHINES.values());
        Set<String> seen = new TreeSet<>();
        machines.forEach((type, blocks) -> {
            Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
            if (id == null || !RegistryCoverageTests.isOurs(id)) {
                return;
            }
            seen.add(id.getPath());
            boolean listed = NOT_MACHINES.containsKey(id.getPath());
            if (covered.contains(type) && listed) {
                problems.put(id.getPath() + "/not_machine", "MachineTests.NOT_MACHINES lists it, but it has a machine case: remove it there");
            } else if (!covered.contains(type) && !listed) {
                problems.put(id.getPath() + "/case", "the blocks " + blocks.stream().map(MachineTests::path).toList()
                        + " create it, but no machine case runs it (MachineTests.RECIPE_MACHINES, PROCESS_MACHINES)"
                        + " and MachineTests.NOT_MACHINES does not list it");
            }
        });
        NOT_MACHINES.keySet().stream().filter(path -> !seen.contains(path)).forEach(path ->
                problems.put(path + "/not_machine", "MachineTests.NOT_MACHINES lists it, but no block of the mod creates it: remove it there"));
    }

    private static Case recipeCase(String key, Block block, RecipeHolder<?> holder) {
        String recipe = holder.id().identifier().toString();
        return switch (holder.value()) {
            case DryingRecipe drying -> new DryingCase(key, block, recipe, drying);
            case MortarPestleRecipe mortar -> new SlotCase(key, block, recipe, mortar.getIngredients(), mortar.getResult(), 1);
            case MixingTableRecipe mixing -> new SlotCase(key, block, recipe, mixing.getIngredients(), mixing.getResult(),
                    MixingTableBlockEntity.OUTPUT_SLOT);
            case MashingRecipe mashing -> new MashingCase(key, block, recipe, mashing);
            default -> throw new IllegalStateException("no case for recipe " + recipe + " (" + holder.value().getClass().getName() + ")");
        };
    }

    /**
     * The first case of each machine block for the hopper and save tests, preferring a case the
     * machine accepts with one step. {@link #everyMachineProcessesOneRecipe} reports the others.
     */
    private static List<Case> firstCasePerBlock(List<Case> cases) {
        Map<Block, Case> first = new LinkedHashMap<>();
        cases.forEach(c -> first.merge(c.block, c, (old, next) -> rank(next) < rank(old) ? next : old));
        return List.copyOf(first.values());
    }

    /** 0 for a case the machine accepts, with one step and a fluid result; higher for the others. */
    private static int rank(Case c) {
        return (c.accepted() ? 0 : 4) + (c.solidResult() ? 2 : 0) + (c.steps() == 1 ? 0 : 1);
    }

    /**
     * One step of a fluid process: its time, how many steps it changes, and the fluid before and
     * after. {@code variant} is empty for a declared stage and is added to the case key otherwise.
     */
    private record Stage(SimpleFluid fluid, int time, int steps, ItemStack input, ItemStack expected, String variant) {
    }

    /**
     * The stage from full fermentation ({@link AlcoholicFluid#FERMENTATION} at its maximum), key
     * suffix {@code /fermented}. The alcohol fluids declare MATURE stages below full fermentation,
     * which the barrel refuses (RC-16). The fermented stage gives every barrel a case that must pass.
     */
    private static Stage fermented(Stage stage) {
        int[] full = {0};
        AlcoholicFluid.FERMENTATION.forEachStep((from, to) -> full[0] = Math.max(full[0], to));
        return new Stage(stage.fluid(), stage.time(), stage.steps(), AlcoholicFluid.FERMENTATION.set(stage.input().copy(), full[0]),
                AlcoholicFluid.FERMENTATION.set(stage.expected().copy(), full[0]), "/fermented");
    }

    /** The stages of {@code type} that each fluid declares, applied to buckets of the fluid, by fluid id. */
    private static Map<SimpleFluid, List<Stage>> declaredStages(Processable.ProcessType type) {
        List<SimpleFluid> fluids = new ArrayList<>();
        SimpleFluid.all().forEach(fluids::add);
        fluids.sort(Comparator.comparing(SimpleFluid::getId));
        Map<SimpleFluid, List<Stage>> declared = new LinkedHashMap<>();
        for (SimpleFluid fluid : fluids) {
            if (!(fluid instanceof Processable processable) || fluid.isEmpty()) {
                continue;
            }
            List<Stage> stages = new ArrayList<>();
            processable.getProcessStages(type, (time, change, from, to) -> {
                List<ItemStack> in = from.apply(filled(Items.BUCKET, fluid, null));
                List<ItemStack> out = to.apply(filled(Items.BUCKET, fluid, null));
                if (!in.isEmpty() && !out.isEmpty()) {
                    stages.add(new Stage(fluid, time, Math.max(1, Math.abs(change)), in.get(0), out.get(0), ""));
                }
            });
            if (!stages.isEmpty()) {
                declared.put(fluid, stages);
            }
        }
        return declared;
    }

    /** A machine block and the recipe it runs. {@link #key} names it in problem keys. */
    private abstract static class Case {
        final String key;
        final Block block;
        final String recipe;

        Case(String key, Block block, String recipe) {
            this.key = key;
            this.block = block;
            this.recipe = recipe;
        }

        void place(GameTestHelper helper) {
            helper.setBlock(MACHINE, block);
        }

        /** The ticks the recipe needs: its declared time, or the machine's constant if it declares none. */
        abstract int recipeTicks();

        /** The ticks the test waits for the output: twice the recipe time. */
        int budget() {
            return 2 * recipeTicks();
        }

        /** The time the recipe declares, 0 if it declares none. */
        int declaredTicks() {
            return 0;
        }

        /** Fluid process steps the case needs (1 for item recipes). */
        int steps() {
            return 1;
        }

        /** False when the machine refuses the inputs before it starts (a fluid stage it cannot process). */
        boolean accepted() {
            return true;
        }

        /** True when a fluid process ends in an item, not a fluid (slurry hardens into dirt). */
        boolean solidResult() {
            return false;
        }

        /** The tick of the save test's save, when the process has started and not finished. */
        abstract int saveTick();

        /** A reason why the machine cannot take the recipe's inputs as declared, if any. */
        Optional<String> inputProblem() {
            return Optional.empty();
        }

        /** The stacks a hopper inserts. */
        abstract List<ItemStack> inputs();

        /** Inserts the inputs: items through the {@link Container}, fluids through the machine's tank. */
        abstract void insert(BlockEntity machine, Map<String, String> problems);

        /** Runs every tick before the output check. A check that fails puts its problem into {@code problems}. */
        void beforeTick(BlockEntity machine, boolean skipAhead, Map<String, String> problems) {
        }

        /** Empty when the machine holds the output; otherwise what it holds. */
        abstract Optional<String> missingOutput(GameTestHelper helper, BlockEntity machine);

        /** The stacks a hopper below the machine must end up with. */
        abstract List<ItemStack> outputs();

        /**
         * True when the recipe has run: {@code everything} (all items around the machine) holds an
         * output item that is not an input item. The hopper count expects the outputs then, and
         * the inputs otherwise.
         */
        boolean produced(GameTestHelper helper, BlockEntity machine, List<ItemStack> everything) {
            Set<Item> inputItems = inputs().stream().map(ItemStack::getItem).collect(Collectors.toSet());
            return everything.stream().anyMatch(stack -> !inputItems.contains(stack.getItem())
                    && outputs().stream().anyMatch(output -> stack.is(output.getItem())));
        }

        /** The progress as the machine shows it, for the save test. */
        abstract String progress(GameTestHelper helper, BlockEntity machine);
    }

    /** A drying table: nine copies of the ingredient in slots 1 to 9, the result in slot 0. */
    private static final class DryingCase extends Case {
        private final DryingRecipe recipeValue;
        private final Item input;

        DryingCase(String key, Block block, String recipe, DryingRecipe recipeValue) {
            super(key, block, recipe);
            this.recipeValue = recipeValue;
            this.input = PSGameTests.firstItem(recipeValue.getInput());
        }

        @Override
        int recipeTicks() {
            return recipeValue.getCookingTime();
        }

        @Override
        int declaredTicks() {
            return recipeValue.getCookingTime();
        }

        @Override
        int saveTick() {
            return 5;
        }

        @Override
        List<ItemStack> inputs() {
            return List.of(new ItemStack(input, 9));
        }

        @Override
        void insert(BlockEntity machine, Map<String, String> problems) {
            for (int slot = 1; slot <= 9; slot++) {
                ((Container) machine).setItem(slot, new ItemStack(input));
            }
        }

        @Override
        Optional<String> missingOutput(GameTestHelper helper, BlockEntity machine) {
            return missingStack(((Container) machine).getItem(0), recipeValue.getResult(), "slot 0", machine);
        }

        @Override
        List<ItemStack> outputs() {
            return List.of(recipeValue.getResult().copy());
        }

        @Override
        String progress(GameTestHelper helper, BlockEntity machine) {
            return "dryingProgress " + ((DryingTableBlockEntity) machine).getDryingProgress();
        }
    }

    /**
     * A mortar and pestle (1 input slot) or a mixing table (3 input slots): one item of each
     * ingredient in the input slots from slot 0 on, the result in the slot after them.
     */
    private static final class SlotCase extends Case {
        private final List<Ingredient> ingredients;
        private final ItemStack result;
        private final int outputSlot;

        SlotCase(String key, Block block, String recipe, List<Ingredient> ingredients, ItemStack result, int outputSlot) {
            super(key, block, recipe);
            this.ingredients = ingredients;
            this.result = result;
            this.outputSlot = outputSlot;
        }

        @Override
        int recipeTicks() {
            return SLOT_MACHINE_TICKS;
        }

        @Override
        int saveTick() {
            return SLOT_MACHINE_TICKS / 2;
        }

        @Override
        Optional<String> inputProblem() {
            return ingredients.size() <= outputSlot ? Optional.empty() : Optional.of(recipe + " declares " + ingredients.size()
                    + " ingredients, but the " + path(block) + " has " + outputSlot + " input slots");
        }

        @Override
        List<ItemStack> inputs() {
            return ingredients.stream().limit(outputSlot).map(ingredient -> new ItemStack(PSGameTests.firstItem(ingredient))).toList();
        }

        @Override
        void insert(BlockEntity machine, Map<String, String> problems) {
            List<ItemStack> inputs = inputs();
            for (int slot = 0; slot < inputs.size(); slot++) {
                ((Container) machine).setItem(slot, inputs.get(slot));
            }
        }

        @Override
        Optional<String> missingOutput(GameTestHelper helper, BlockEntity machine) {
            return missingStack(((Container) machine).getItem(outputSlot), result, "slot " + outputSlot, machine);
        }

        @Override
        List<ItemStack> outputs() {
            return List.of(result.copy());
        }

        /** The progress arrow of the machine's menu, which shows the private progress counter. */
        @Override
        String progress(GameTestHelper helper, BlockEntity machine) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            AbstractContainerMenu menu = ((MenuProvider) machine).createMenu(0, player.getInventory(), player);
            return switch (menu) {
                case MortarPestleScreenHandler mortar -> "arrow " + mortar.getScaledProgress() + "/26, crafting " + mortar.isCrafting();
                case MixingTableScreenHandler mixing -> "arrow " + mixing.getScaledProgress() + "/26, crafting " + mixing.isCrafting();
                default -> throw new IllegalStateException("unexpected menu " + menu);
            };
        }
    }

    /** A mash tub: a bucket of the base fluid, then the ingredients through {@link MashTubBlockEntity#depositIngredient}. */
    private static final class MashingCase extends Case {
        private final MashingRecipe recipeValue;

        MashingCase(String key, Block block, String recipe, MashingRecipe recipeValue) {
            super(key, block, recipe);
            this.recipeValue = recipeValue;
        }

        @Override
        int recipeTicks() {
            return (recipeValue.getStewTime() + STEW_START_STEPS + 1) * STEW_STEP_TICKS;
        }

        /** Before the second stew step: the stew needs at least two steps (it starts at -2 or lower). */
        @Override
        int saveTick() {
            return STEW_STEP_TICKS / 2;
        }

        @Override
        List<ItemStack> inputs() {
            List<ItemStack> inputs = new ArrayList<>();
            inputs.add(filled(Items.BUCKET, recipeValue.getPoolFluid().fluid(), recipeValue.getPoolFluid().attributes()));
            recipeValue.getIngredients().forEach(ingredient -> inputs.add(new ItemStack(PSGameTests.firstItem(ingredient))));
            return inputs;
        }

        @Override
        void insert(BlockEntity machine, Map<String, String> problems) {
            MashTubBlockEntity tub = (MashTubBlockEntity) machine;
            for (ItemStack stack : inputs()) {
                String name = stack.toString();
                InteractionResult result = tub.depositIngredient(stack).getResult();
                if (result != InteractionResult.SUCCESS) {
                    problems.put(key + "/inputs", "depositIngredient(" + name + ") returned " + result + " for " + recipe);
                }
            }
        }

        @Override
        Optional<String> missingOutput(GameTestHelper helper, BlockEntity machine) {
            Resovoir tank = ((MashTubBlockEntity) machine).getTank(Direction.UP);
            boolean done = tank.getFluidType() == recipeValue.getOutputFluid().fluid()
                    && attributesMatch(recipeValue.getOutputFluid().attributes(), tank.getContents().getAttributes());
            return done ? Optional.empty() : Optional.of("the tank holds " + describe(tank) + ", expected "
                    + recipeValue.getOutputFluid().fluid().getId() + " " + recipeValue.getOutputFluid().attributes()
                    + "; supplied ingredients " + supplied((MashTubBlockEntity) machine));
        }

        @Override
        List<ItemStack> outputs() {
            return List.of(new ItemStack(Items.BUCKET));
        }

        /** The empty bucket appears as soon as the base fluid goes in, so the recipe has run when the tank holds its result. */
        @Override
        boolean produced(GameTestHelper helper, BlockEntity machine, List<ItemStack> everything) {
            return missingOutput(helper, machine).isEmpty();
        }

        /** The mash tub shows the supplied ingredients and the tank. The stew progress is private and not shown. */
        @Override
        String progress(GameTestHelper helper, BlockEntity machine) {
            MashTubBlockEntity tub = (MashTubBlockEntity) machine;
            return "supplied " + supplied(tub) + ", tank " + describe(tub.getTank(Direction.UP));
        }
    }

    /** A fluid process: a bucket of the fluid at the stage's start state goes into the tank. */
    private static final class FluidCase extends Case {
        private final Processable.ProcessType type;
        private final Stage stage;
        /** True after the first skip, which checks the step duration. */
        private boolean durationChecked;

        FluidCase(String key, Block block, Processable.ProcessType type, Stage stage) {
            super(key, block, stage.fluid().getId() + " " + type + " stage" + (stage.variant().isEmpty() ? "" : " (" + stage.variant().substring(1) + ")"));
            this.type = type;
            this.stage = stage;
        }

        @Override
        void place(GameTestHelper helper) {
            if (type == Processable.ProcessType.DISTILL) {
                // The distillery pours its result into the flask it faces.
                helper.setBlock(MACHINE, block.defaultBlockState().setValue(DistilleryBlock.FACING, Direction.EAST));
                helper.setBlock(MACHINE.east(), PSBlocks.FLASK);
            } else {
                super.place(helper);
            }
        }

        @Override
        int recipeTicks() {
            return stage.time() * stage.steps();
        }

        /** Twice the time that is left after the test skips ahead, plus the tick that starts each step. */
        @Override
        int budget() {
            return 2 * stage.steps() * (FLUID_TICKS_LEFT + 2);
        }

        @Override
        int steps() {
            return stage.steps();
        }

        @Override
        int saveTick() {
            return FLUID_TICKS_LEFT / 2 + 2;
        }

        @Override
        List<ItemStack> inputs() {
            List<ItemStack> inputs = new ArrayList<>();
            for (int i = 0; i < FLUID_BUCKETS; i++) {
                inputs.add(stage.input().copy());
            }
            return inputs;
        }

        @Override
        void insert(BlockEntity machine, Map<String, String> problems) {
            inputs().forEach(((FlaskBlockEntity) machine).getTank(Direction.UP)::deposit);
        }

        @Override
        boolean solidResult() {
            FluidContainer container = FluidContainer.of(stage.expected(), null);
            return container == null || MutableFluidContainer.of(stage.expected()).getFluid().isEmpty();
        }

        /** True when the fluid accepts the stage's input for this process ({@link Processable#getProcessingTime}). */
        @Override
        boolean accepted() {
            Resovoir tank = new Resovoir(FluidVolumes.VAT, new Resovoir.ChangeListener() {
                @Override
                public void onDrain(Resovoir resovoir) {
                }

                @Override
                public void onFill(Resovoir resovoir, int amountFilled) {
                }
            });
            inputs().forEach(tank::deposit);
            return ((Processable) stage.fluid()).getProcessingTime(tank, type, tank) != Processable.UNCONVERTABLE;
        }

        /**
         * Skips ahead to {@link #FLUID_TICKS_LEFT} ticks before the end of the current step. The
         * first skip comes at the start of the first step, so it first checks that the machine
         * needs the time the stage declares ({@code /duration}). A later skip can come in the tick
         * after the last step, when the machine already needs the time of the next stage.
         */
        @Override
        void beforeTick(BlockEntity machine, boolean skipAhead, Map<String, String> problems) {
            FluidProcessingBlockEntity processing = (FluidProcessingBlockEntity) machine;
            int needed = processing.getTimeNeeded();
            if (skipAhead && needed > FLUID_TICKS_LEFT && processing.getTimeProcessed() < needed - FLUID_TICKS_LEFT) {
                if (!durationChecked && needed != stage.time()) {
                    problems.put(key + "/duration", "a step takes " + needed + " ticks in the " + path(block) + ", but the "
                            + type + " stage declares " + stage.time() + " ticks");
                }
                durationChecked = true;
                processing.setTimeProcessed(needed - FLUID_TICKS_LEFT);
            }
        }

        @Override
        Optional<String> missingOutput(GameTestHelper helper, BlockEntity machine) {
            FluidContainer container = FluidContainer.of(stage.expected(), null);
            SimpleFluid expectedFluid = container == null ? null : MutableFluidContainer.of(stage.expected()).getFluid();
            List<Resovoir> tanks = new ArrayList<>();
            tanks.add(((FlaskBlockEntity) machine).getTank(Direction.UP));
            if (type == Processable.ProcessType.DISTILL && helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE.east())) instanceof FlaskBlockEntity flask) {
                tanks.add(flask.getTank(Direction.WEST));
            }
            if (expectedFluid != null && !expectedFluid.isEmpty()) {
                CompoundTag attributes = MutableFluidContainer.of(stage.expected()).getAttributes();
                if (tanks.stream().anyMatch(tank -> tank.getFluidType() == expectedFluid
                        && attributesMatch(attributes, tank.getContents().getAttributes()))) {
                    return Optional.empty();
                }
                return Optional.of("the tanks hold " + tanks.stream().map(MachineTests::describe).toList() + ", expected "
                        + expectedFluid.getId() + " " + attributes + " (" + progress(helper, machine) + ")");
            }
            boolean solids = machine instanceof MashTubBlockEntity tub && tub.solidContents.is(stage.expected().getItem())
                    || droppedItems(helper).stream().anyMatch(entity -> entity.getItem().is(stage.expected().getItem()));
            return solids ? Optional.empty() : Optional.of("no " + stage.expected() + " in the machine or on the ground; the tanks hold "
                    + tanks.stream().map(MachineTests::describe).toList() + " (" + progress(helper, machine) + ")");
        }

        @Override
        List<ItemStack> outputs() {
            return List.of(new ItemStack(Items.BUCKET, FLUID_BUCKETS));
        }

        @Override
        String progress(GameTestHelper helper, BlockEntity machine) {
            FluidProcessingBlockEntity processing = (FluidProcessingBlockEntity) machine;
            return "timeProcessed " + processing.getTimeProcessed() + ", timeNeeded " + processing.getTimeNeeded();
        }
    }

    // Runs

    /** Runs one case: sets it up on its first tick, then calls {@link #step} every tick. */
    private abstract static class Run implements TickSteps.Step {
        final GameTestHelper helper;
        final Case c;
        final Map<String, String> problems;
        int ticks = -1;

        Run(GameTestHelper helper, Case c, Map<String, String> problems) {
            this.helper = helper;
            this.c = c;
            this.problems = problems;
        }

        /** Where the run is, for the messages of {@code /threw} and {@code /gone}. */
        abstract String phase();

        /** The most server ticks the run takes: the tick that sets it up, then the ticks it waits. */
        abstract int maxTicks();

        void setUp(BlockEntity machine) {
            c.insert(machine, problems);
        }

        abstract boolean step(BlockEntity machine);

        @Override
        public boolean tick() {
            try {
                if (ticks < 0) {
                    RegistryCoverageTests.clearArea(helper);
                    droppedItems(helper).forEach(ItemEntity::discard);
                    helper.assertTrue(helper.getLevel().isPositionEntityTicking(helper.absolutePos(MACHINE)),
                            "the machine position is in an entity-ticking chunk");
                    c.place(helper);
                    setUp(machine());
                    ticks = 0;
                    return false;
                }
                ticks++;
                BlockEntity machine = machine();
                if (machine == null) {
                    problems.put(c.key + "/gone", "the machine is gone after " + ticks + " ticks (" + phase() + "): "
                            + helper.getBlockState(MACHINE));
                    return true;
                }
                return step(machine);
            } catch (RuntimeException e) {
                OrangeSunshine.LOGGER.error("[{}] threw ({})", c.key, phase(), e);
                problems.put(c.key + "/threw", "threw after " + ticks + " ticks (" + phase() + "): " + e);
                return true;
            }
        }

        BlockEntity machine() {
            BlockEntity machine = helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE));
            return machine != null && machine.getBlockState().is(c.block) ? machine : null;
        }
    }

    /** Inserts the inputs and waits for the output. */
    private static final class ProcessRun extends Run {
        ProcessRun(GameTestHelper helper, Case c, Map<String, String> problems) {
            super(helper, c, problems);
        }

        @Override
        String phase() {
            return "process";
        }

        @Override
        int maxTicks() {
            return 1 + c.budget();
        }

        @Override
        void setUp(BlockEntity machine) {
            c.inputProblem().ifPresent(problem -> problems.put(c.key + "/inputs", problem));
            super.setUp(machine);
        }

        @Override
        boolean step(BlockEntity machine) {
            c.beforeTick(machine, true, problems);
            Optional<String> missing = c.missingOutput(helper, machine);
            if (missing.isEmpty()) {
                if (c.declaredTicks() > 0 && ticks * 2 < c.declaredTicks()) {
                    problems.put(c.key + "/time", "finished after " + ticks + " ticks, but " + c.recipe + " declares "
                            + c.declaredTicks() + " ticks");
                }
                return true;
            }
            if (ticks >= c.budget()) {
                problems.put(c.key + "/output", "no output of " + c.recipe + " after " + ticks + " ticks (twice the recipe time): " + missing.get());
                return true;
            }
            return false;
        }
    }

    /**
     * A hopper above inserts the inputs, a hopper below extracts the outputs. Two checks with
     * their own keys, so a known gap of one does not hide the other: {@code /hopper/delivery}
     * (the bottom hopper ends with the outputs and the top hopper is empty) and
     * {@code /hopper/count} (no item is lost or duplicated, wherever it ends up).
     */
    private static final class HopperRun extends Run {
        HopperRun(GameTestHelper helper, Case c, Map<String, String> problems) {
            super(helper, c, problems);
        }

        @Override
        String phase() {
            return "hopper";
        }

        /** The recipe's budget, plus the hopper moves of every input and output. */
        private int budget() {
            return c.budget() + HOPPER_TICKS_PER_ITEM * (count(c.inputs()) + count(c.outputs()) + 2);
        }

        @Override
        int maxTicks() {
            return 1 + budget();
        }

        @Override
        void setUp(BlockEntity machine) {
            helper.setBlock(ABOVE, Blocks.HOPPER);
            helper.setBlock(BELOW, Blocks.HOPPER);
            Container top = helper.getBlockEntity(ABOVE, HopperBlockEntity.class);
            List<ItemStack> inputs = merged(c.inputs());
            if (inputs.size() > top.getContainerSize()) {
                problems.put(c.key + "/hopper/slots", "the inputs " + inputs + " need more slots than a hopper has");
            }
            for (int slot = 0; slot < Math.min(inputs.size(), top.getContainerSize()); slot++) {
                top.setItem(slot, inputs.get(slot));
            }
        }

        /**
         * Skips ahead ({@link Case#beforeTick}) only when every input is in the machine. A tank
         * that has processed refuses more fluid with other attributes (a matured alcohol refuses
         * an unmatured bucket), and in real time every bucket is in long before a step ends.
         */
        @Override
        boolean step(BlockEntity machine) {
            Container top = helper.getBlockEntity(ABOVE, HopperBlockEntity.class);
            Container bottom = helper.getBlockEntity(BELOW, HopperBlockEntity.class);
            Set<Item> inputItems = c.inputs().stream().map(ItemStack::getItem).collect(Collectors.toSet());
            boolean delivered = top.isEmpty() && !(machine instanceof Container container
                    && stacks(container).stream().anyMatch(stack -> inputItems.contains(stack.getItem())));
            c.beforeTick(machine, delivered, problems);
            boolean done = top.isEmpty() && holds(bottom, c.outputs());
            if (!done && ticks < budget()) {
                return false;
            }
            List<ItemStack> machineItems = machine instanceof Container container ? stacks(container) : List.of();
            List<ItemStack> dropped = droppedItems(helper).stream().map(ItemEntity::getItem).toList();
            List<ItemStack> everything = new ArrayList<>(stacks(top));
            everything.addAll(machineItems);
            everything.addAll(stacks(bottom));
            everything.addAll(dropped);
            String where = "after " + ticks + " ticks the top hopper holds " + stacks(top) + ", the machine " + machineItems
                    + ", the bottom hopper " + stacks(bottom) + ", the ground " + dropped;
            if (!done) {
                problems.put(c.key + "/hopper/delivery", where + "; expected only " + c.outputs() + " in the bottom hopper from the inputs "
                        + c.inputs());
            }
            boolean produced = c.produced(helper, machine, everything);
            int expected = produced ? count(c.outputs()) : count(c.inputs());
            if (count(everything) != expected) {
                problems.put(c.key + "/hopper/count", where + " (" + count(everything) + " items); expected " + expected
                        + (produced ? " items, the outputs " + c.outputs() : " items, the inputs " + c.inputs() + ", as the recipe did not run"));
            }
            return true;
        }
    }

    /**
     * Runs the case once without interruption and records what the machine ends with
     * ({@link #snapshot}). Then runs it again, saves and loads the machine in the middle of the
     * process, and waits for the output. The resumed machine must end with exactly the same
     * inventory, tanks and dropped items, so a load that restores consumed inputs or doubles the
     * output fails ({@code /final}).
     */
    private static final class SaveLoadRun extends Run {
        private boolean referenceDone;
        private @Nullable List<String> reference;
        private int savedAt = -1;

        SaveLoadRun(GameTestHelper helper, Case c, Map<String, String> problems) {
            super(helper, c, problems);
        }

        @Override
        String phase() {
            return !referenceDone ? "uninterrupted run" : savedAt < 0 ? "before the save" : "after the load";
        }

        /** The uninterrupted run, then the run with the save and load. */
        @Override
        int maxTicks() {
            return 2 * (1 + c.budget());
        }

        @Override
        boolean step(BlockEntity machine) {
            if (!referenceDone) {
                c.beforeTick(machine, true, problems);
                Optional<String> missing = c.missingOutput(helper, machine);
                if (missing.isEmpty()) {
                    reference = snapshot(helper, machine);
                } else if (ticks >= c.budget()) {
                    problems.put(c.key + "/reference", "no output in an uninterrupted run after " + ticks + " ticks: " + missing.get());
                } else {
                    return false;
                }
                referenceDone = true;
                // Set up the case again for the interrupted run (Run#tick).
                ticks = -1;
                return false;
            }
            if (savedAt < 0) {
                c.beforeTick(machine, true, problems);
                if (ticks < c.saveTick()) {
                    return false;
                }
                if (c.missingOutput(helper, machine).isEmpty()) {
                    problems.put(c.key + "/save", "finished before tick " + c.saveTick() + ", so the test cannot save it mid-process");
                    return true;
                }
                String before = c.progress(helper, machine);
                String fresh = c.progress(helper, freshMachine(helper, machine));
                if (before.equals(fresh)) {
                    problems.put(c.key + "/save", "at tick " + ticks + " the progress (" + before
                            + ") equals that of a freshly placed machine, so the test cannot save it mid-process");
                    return true;
                }
                RegistryAccess registries = helper.getLevel().registryAccess();
                CompoundTag saved = machine.saveWithFullMetadata(registries);
                BlockEntity loaded = BlockEntity.loadStatic(machine.getBlockPos(), machine.getBlockState(), saved, registries);
                if (loaded == null) {
                    problems.put(c.key + "/save", "loadStatic returned null for " + saved);
                    return true;
                }
                String after = c.progress(helper, loaded);
                if (!before.equals(after)) {
                    problems.put(c.key + "/progress", "progress before the save: " + before + "; after the load: " + after);
                }
                inventoryDifference(machine, loaded).ifPresent(difference -> problems.put(c.key + "/inventory", difference));
                // Like a chunk reload: the loaded block entity replaces the running one and keeps ticking.
                helper.getLevel().setBlockEntity(loaded);
                savedAt = ticks;
                return false;
            }
            Optional<String> missing = c.missingOutput(helper, machine);
            if (missing.isEmpty()) {
                List<String> finished = snapshot(helper, machine);
                if (reference != null && !finished.equals(reference)) {
                    problems.put(c.key + "/final", "after the reload at tick " + savedAt + " the machine finished with " + finished
                            + "; the uninterrupted run finished with " + reference);
                }
                return true;
            }
            if (ticks >= c.budget()) {
                problems.put(c.key + "/resume", "no output " + (ticks - savedAt) + " ticks after the reload at tick " + savedAt
                        + " (twice the recipe time is " + c.budget() + " ticks): " + missing.get());
                return true;
            }
            return false;
        }
    }

    /** A new block entity of the machine's block, as a freshly placed machine has it. */
    private static BlockEntity freshMachine(GameTestHelper helper, BlockEntity machine) {
        BlockEntity fresh = ((EntityBlock) machine.getBlockState().getBlock()).newBlockEntity(machine.getBlockPos(), machine.getBlockState());
        Objects.requireNonNull(fresh, "no block entity for " + machine.getBlockState()).setLevel(helper.getLevel());
        return fresh;
    }

    /**
     * What the machine holds and what lies around it when a case finishes: every slot, its tanks,
     * a mash tub's supplied ingredients and solid contents, the flask a distillery fills, and the
     * dropped items. Two runs of one case must end with the same snapshot.
     */
    private static List<String> snapshot(GameTestHelper helper, BlockEntity machine) {
        List<String> state = new ArrayList<>();
        if (machine instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                state.add("slot " + slot + ": " + describe(container.getItem(slot)));
            }
        }
        if (machine instanceof FlaskBlockEntity flask) {
            state.add("tank: " + describe(flask.getTank(Direction.UP)));
            if (flask.getTank(Direction.DOWN) != flask.getTank(Direction.UP)) {
                state.add("lower tank: " + describe(flask.getTank(Direction.DOWN)));
            }
        }
        if (machine instanceof MashTubBlockEntity tub) {
            state.add("supplied: " + supplied(tub));
            state.add("solid contents: " + describe(tub.solidContents));
        }
        if (helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE.east())) instanceof FlaskBlockEntity flask) {
            state.add("east flask: " + describe(flask.getTank(Direction.WEST)));
        }
        droppedItems(helper).stream().map(entity -> "dropped: " + describe(entity.getItem())).sorted().forEach(state::add);
        return state;
    }

    // Storage that must survive a save and load

    /** The solid contents a mash tub keeps after fermenting slurry ({@code MashTubBlockEntity.solidContents}). */
    private static void mashTubSolidsSurviveSaveLoad(GameTestHelper helper, Map<String, String> problems) {
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(MACHINE, PSBlocks.MASH_TUB);
        MashTubBlockEntity tub = helper.getBlockEntity(MACHINE, MashTubBlockEntity.class);
        tub.solidContents = new ItemStack(Items.DIRT, 4);
        tub.getTank(Direction.UP).deposit(filled(Items.BUCKET, PSFluids.SLURRY, null));
        saveAndLoad(helper, tub).ifPresentOrElse(
                loaded -> inventoryDifference(tub, loaded).ifPresent(difference -> problems.put("mash_tub/solid_contents/inventory", difference)),
                () -> problems.put("mash_tub/solid_contents/save", "loadStatic returned null"));
    }

    /** Drinks placed on a block ({@code PlacedDrinksBlock.Data}), two stacked and one beside them. */
    private static void placedDrinksSurviveSaveLoad(GameTestHelper helper, Map<String, String> problems) {
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(MACHINE.below(), Blocks.STONE);
        helper.setBlock(MACHINE, PSBlocks.PLACED_DRINK);
        PlacedDrinksBlock.Data drinks = helper.getBlockEntity(MACHINE, PlacedDrinksBlock.Data.class);
        ItemStack cup = filled(PSItems.STONE_CUP, PSFluids.WHEAT, null);
        drinks.placeDrink(new BlockPos(4, 0, 4), cup.copy(), 90);
        drinks.placeDrink(new BlockPos(4, 0, 4), cup.copy(), 90);
        drinks.placeDrink(new BlockPos(12, 0, 10), new ItemStack(Items.GLASS_BOTTLE), 180);
        List<String> before = drinkList(drinks);
        if (before.size() != 3) {
            problems.put("placed_drink/place", "placed 3 drinks, the block holds " + before);
        }
        saveAndLoad(helper, drinks).ifPresentOrElse(loaded -> {
            List<String> after = drinkList((PlacedDrinksBlock.Data) loaded);
            if (!before.equals(after)) {
                problems.put("placed_drink/inventory", "drinks before the save: " + before + "; after the load: " + after);
            }
        }, () -> problems.put("placed_drink/save", "loadStatic returned null"));
        RegistryCoverageTests.clearArea(helper);
    }

    private static Optional<BlockEntity> saveAndLoad(GameTestHelper helper, BlockEntity blockEntity) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        return Optional.ofNullable(BlockEntity.loadStatic(blockEntity.getBlockPos(), blockEntity.getBlockState(),
                blockEntity.saveWithFullMetadata(registries), registries));
    }

    private static List<String> drinkList(PlacedDrinksBlock.Data drinks) {
        List<String> list = new ArrayList<>();
        drinks.forEachDrink((y, drink) -> {
            list.add(drink.x() + "," + drink.z() + " rotation " + drink.rotation() + ": " + drink.stack() + " " + drink.stack().getComponentsPatch());
            return 0.1F;
        });
        return list;
    }

    // Helpers

    /** A container of {@code item} filled with {@code fluid} as far as it holds. */
    static ItemStack filled(Item item, SimpleFluid fluid, CompoundTag attributes) {
        return MutableFluidContainer.of(new ItemStack(item))
                .withFluid(fluid)
                .withLevel(Integer.MAX_VALUE)
                .withAttributes(attributes)
                .asStack();
    }

    /**
     * True when every attribute of {@code expected} has its value in {@code actual}. A missing
     * numeric attribute counts as 0, the default of every fluid attribute.
     */
    private static boolean attributesMatch(CompoundTag expected, CompoundTag actual) {
        Set<String> keys = new TreeSet<>(expected.keySet());
        keys.addAll(actual.keySet());
        for (String key : keys) {
            Tag a = expected.get(key);
            Tag b = actual.get(key);
            if (!Objects.equals(a, b) && !(a == null && isZero(b)) && !(b == null && isZero(a))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isZero(Tag tag) {
        return tag instanceof NumericTag number && number.box().doubleValue() == 0;
    }

    private static Optional<String> missingStack(ItemStack actual, ItemStack expected, String slot, BlockEntity machine) {
        if (actual.is(expected.getItem()) && actual.getCount() >= expected.getCount()) {
            return Optional.empty();
        }
        return Optional.of(slot + " holds " + actual + ", expected " + expected + "; the machine holds " + stacks((Container) machine));
    }

    private static Optional<String> inventoryDifference(BlockEntity a, BlockEntity b) {
        List<String> differences = new ArrayList<>();
        if (a instanceof Container first && b instanceof Container second) {
            for (int slot = 0; slot < first.getContainerSize(); slot++) {
                if (!ItemStack.matches(first.getItem(slot), second.getItem(slot))) {
                    differences.add("slot " + slot + ": " + first.getItem(slot) + " before, " + second.getItem(slot) + " after");
                }
            }
        }
        if (a instanceof FlaskBlockEntity first && b instanceof FlaskBlockEntity second) {
            String before = describe(first.getTank(Direction.UP));
            String after = describe(second.getTank(Direction.UP));
            if (!before.equals(after)) {
                differences.add("tank: " + before + " before, " + after + " after");
            }
        }
        if (a instanceof MashTubBlockEntity first && b instanceof MashTubBlockEntity second) {
            if (!supplied(first).equals(supplied(second))) {
                differences.add("supplied ingredients: " + supplied(first) + " before, " + supplied(second) + " after");
            }
            if (!ItemStack.matches(first.solidContents, second.solidContents)) {
                differences.add("solid contents: " + first.solidContents + " before, " + second.solidContents + " after");
            }
        }
        return differences.isEmpty() ? Optional.empty() : Optional.of(String.join("; ", differences));
    }

    private static Map<String, Integer> supplied(MashTubBlockEntity tub) {
        return tub.getSuppliedIngredients().object2IntEntrySet().stream().collect(Collectors.toMap(
                entry -> BuiltInRegistries.ITEM.getKey(entry.getKey()).getPath(), entry -> entry.getIntValue(), Integer::sum, TreeMap::new));
    }

    private static String describe(Resovoir tank) {
        return tank.isEmpty() ? "nothing" : tank.getLevel() + " " + tank.getFluidType().getId() + " " + tank.getContents().getAttributes();
    }

    /** The item entities around the machine and its hoppers. */
    private static List<ItemEntity> droppedItems(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MACHINE)).inflate(2));
    }

    private static String describe(ItemStack stack) {
        return stack.isEmpty() ? "empty" : stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()) + " " + stack.getComponentsPatch();
    }

    private static List<ItemStack> stacks(Container container) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (!container.getItem(slot).isEmpty()) {
                stacks.add(container.getItem(slot).copy());
            }
        }
        return stacks;
    }

    /** {@code stacks} with equal items merged into full stacks. */
    private static List<ItemStack> merged(List<ItemStack> stacks) {
        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack stack : stacks) {
            ItemStack rest = stack.copy();
            for (ItemStack held : merged) {
                if (ItemStack.isSameItemSameComponents(held, rest) && held.getCount() < held.getMaxStackSize()) {
                    int moved = Math.min(rest.getCount(), held.getMaxStackSize() - held.getCount());
                    held.grow(moved);
                    rest.shrink(moved);
                }
            }
            if (!rest.isEmpty()) {
                merged.add(rest);
            }
        }
        return merged;
    }

    private static int count(List<ItemStack> stacks) {
        return stacks.stream().mapToInt(ItemStack::getCount).sum();
    }

    /** True when {@code container} holds at least each of {@code expected} (same item, at least the count). */
    private static boolean holds(Container container, List<ItemStack> expected) {
        return expected.stream().allMatch(stack -> stacks(container).stream()
                .filter(held -> held.is(stack.getItem()))
                .mapToInt(ItemStack::getCount)
                .sum() >= stack.getCount());
    }

    private static String path(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    /** {@code <prefix><name><suffix>} for each name: the known-gap keys of one finding. */
    private static String[] keys(String prefix, String suffix, String... names) {
        return Arrays.stream(names).map(name -> prefix + name + suffix).toArray(String[]::new);
    }
}
