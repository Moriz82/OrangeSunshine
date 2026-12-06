package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.google.gson.JsonObject;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.DistilleryBlock;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.DistilleryBlockEntity;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.entity.RealityRiftEntity;
import moriz.orangesunshine.fluid.AlcoholicFluid;
import moriz.orangesunshine.fluid.ChemicalExtractFluid;
import moriz.orangesunshine.fluid.FluidVolumes;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.fluid.container.Resovoir;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.recipe.MachineInput;
import moriz.orangesunshine.recipe.PSRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests of the owner-approved synthetic chains (feature spec 5.2, Plan 3 Task 11): each chain
 * runs from its raw inputs through the recipe of every step, the two mixing table recipes with
 * the same base tell apart by their third input (judgment call 1, R24), the counterfeit press
 * laces its PERC-30 (4.7), a closing reality rift drops rift salt, and the 25B blotter has its
 * tooltip.
 */
final class SyntheticChainTests {
    static final String CHAINS = "every_synthetic_chain_completes";
    static final String MIXING = "glassmelt_and_angel_wash_differ";
    static final String PRESSED = "pressed_fentanyl_pill_is_laced";
    static final String RIFT = "closing_rift_drops_salt";
    static final String NBOME_TOOLTIP = "nbome_blotter_tooltip_is_bitter";
    static final String DISTILLED_SPIRIT = "distilled_wheat_makes_sunshine_spirit";
    static final String SPIRIT_YIELD = "sunshine_spirit_yield_per_bucket";
    static final String LSA_YIELD = "lsa_blotter_yield_per_container";

    /** Where the distillery stands; the flask it pours into is east of it. */
    private static final BlockPos DISTILLERY_POS = new BlockPos(1, 2, 1);
    /** Distillery ticks until one distillation step must be done: one to start, one to finish, with a margin. */
    private static final int DISTILLERY_TICKS = 20;

    /** Feature spec 5.2: the 25B blotter tab tooltip, and the English text of its key. */
    private static final String NBOME_TOOLTIP_KEY = "tooltip.orangesunshine.nbome_blotter";
    private static final String NBOME_TOOLTIP_TEXT = "Bitter. Numbs the tongue.";

    /** Manual rift ticks until it must have closed: it shrinks by 1/20 per tick from at most 1. */
    private static final int RIFT_TICKS = 200;
    private static final BlockPos RIFT_POS = new BlockPos(1, 2, 1);

    private SyntheticChainTests() {
    }

    /** How a step makes its output. */
    private enum Kind {
        CRAFTING, DRYING, MORTAR_PESTLE, MIXING, COMPOUND_EXTRACTOR, COMPOUND_COMPRESSOR, BUNSEN_BURNER, TRAY
    }

    /** One step of a chain: its inputs (raw or made by an earlier step) and the output it must make. */
    private record Step(Kind kind, List<String> inputs, String output) {
        Step(Kind kind, String output, String... inputs) {
            this(kind, List.of(inputs), output);
        }
    }

    /**
     * Inputs that no step of the chains makes: vanilla items, psych ore, rift salt (a rift drop),
     * the morphine bottle and the joint (feature spec 5.1 chains), blotter paper and oxycodone (a
     * prescription drug). A {@code fluid:} input is a wooden mug of that once distilled mash fluid.
     */
    private static final Set<String> RAW = Set.of("psych_ore", "rift_salt", "morphine_bottle", "weed_joint", "blotter", "oxycodone");

    /** The feature spec 5.2 chains, in order, so each made input comes from an earlier step. */
    private static final List<List<Step>> CHAINS_5_2 = List.of(
            List.of(new Step(Kind.MORTAR_PESTLE, "psych_dust", "psych_ore"),
                    new Step(Kind.CRAFTING, "sunshine_spirit", "minecraft:glass_bottle", "fluid:wheat"),
                    new Step(Kind.CRAFTING, "sunshine_spirit", "minecraft:glass_bottle", "fluid:potato"),
                    new Step(Kind.CRAFTING, "sunshine_spirit", "minecraft:glass_bottle", "fluid:sugar_cane")),
            List.of(new Step(Kind.MIXING, "glassmelt_base", "psych_dust", "sunshine_spirit", "minecraft:glass_pane"),
                    new Step(Kind.BUNSEN_BURNER, "shard_slurry", "glassmelt_base"),
                    new Step(Kind.TRAY, "crystal_meth", "shard_slurry")),
            List.of(new Step(Kind.COMPOUND_EXTRACTOR, "void_paste", "rift_salt", "psych_dust"),
                    new Step(Kind.COMPOUND_COMPRESSOR, "fentanyl_powder", "void_paste")),
            List.of(new Step(Kind.MIXING, "angel_wash", "psych_dust", "sunshine_spirit", "minecraft:feather"),
                    new Step(Kind.CRAFTING, "wet_joint", "angel_wash", "weed_joint"),
                    new Step(Kind.DRYING, "angel_dust", "angel_wash")),
            List.of(new Step(Kind.MIXING, "bitter_ink", "psych_dust", "minecraft:ink_sac"),
                    new Step(Kind.CRAFTING, "nbome_blotter", "bitter_ink", "blotter")),
            List.of(new Step(Kind.CRAFTING, "fizz_grit", "psych_dust", "minecraft:sugar"),
                    new Step(Kind.DRYING, "flakka_gravel", "fizz_grit")),
            List.of(new Step(Kind.COMPOUND_EXTRACTOR, "shade_oil", "psych_dust", "sunshine_spirit"),
                    new Step(Kind.BUNSEN_BURNER, "black_tar", "morphine_bottle", "shade_oil")),
            List.of(new Step(Kind.CRAFTING, "rose_dust", "psych_dust", "minecraft:rose_bush"),
                    new Step(Kind.COMPOUND_COMPRESSOR, "two_cb", "rose_dust")),
            List.of(new Step(Kind.COMPOUND_COMPRESSOR, "pill_binder", "psych_dust", "minecraft:clay_ball"),
                    new Step(Kind.COMPOUND_COMPRESSOR, "perc_30", "pill_binder", "fentanyl_powder"),
                    new Step(Kind.COMPOUND_COMPRESSOR, "perc_30", "pill_binder", "oxycodone")));

    /**
     * Every feature spec 5.2 chain completes: each step's recipe, found by the recipe manager for
     * the step's machine, makes the step's output from items that are raw or that an earlier step
     * made.
     */
    static void everySyntheticChainCompletes(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Set<String> made = new HashSet<>();
        for (List<Step> chain : CHAINS_5_2) {
            for (Step step : chain) {
                List<ItemStack> inputs = new ArrayList<>();
                for (String input : step.inputs()) {
                    if (!input.contains(":") && !RAW.contains(input) && !made.contains(input)) {
                        problems.add(step.output() + " needs " + input + ", which no earlier step made");
                    }
                    inputs.add(stack(helper, input));
                }
                Item expected = item(helper, step.output());
                Optional<ItemStack> result = make(helper.getLevel(), step.kind(), inputs);
                if (result.isEmpty()) {
                    problems.add(step.kind() + " " + step.inputs() + " matches no recipe, expected " + step.output());
                } else if (!result.get().is(expected)) {
                    problems.add(step.kind() + " " + step.inputs() + " made " + result.get() + ", expected " + step.output());
                } else {
                    made.add(step.output());
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Judgment call 1 (R24): psych dust and sunshine spirit alone make nothing on the mixing table.
     * A glass pane makes glassmelt base (meth), a feather makes angel wash (PCP).
     */
    static void glassmeltAndAngelWashDiffer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ItemStack> base = List.of(stack(helper, "psych_dust"), stack(helper, "sunshine_spirit"));
        helper.assertTrue(make(level, Kind.MIXING, base).isEmpty(), "psych_dust and sunshine_spirit alone match no mixing recipe");
        assertMakes(helper, Kind.MIXING, with(base, new ItemStack(Items.GLASS_PANE)), "glassmelt_base");
        assertMakes(helper, Kind.MIXING, with(base, new ItemStack(Items.FEATHER)), "angel_wash");
        helper.succeed();
    }

    /**
     * Feature spec 4.7: the counterfeit press (pill binder and fentanyl powder) makes a PERC-30 that
     * holds fentanyl. The genuine press (pill binder and oxycodone) makes one without contents.
     */
    static void pressedFentanylPillIsLaced(GameTestHelper helper) {
        ItemStack laced = assertMakes(helper, Kind.COMPOUND_COMPRESSOR,
                List.of(stack(helper, "pill_binder"), stack(helper, "fentanyl_powder")), "perc_30");
        helper.assertValueEqual(PSDataComponents.PillContents.FENTANYL, laced.get(PSDataComponents.PILL_CONTENTS),
                "pill contents of the counterfeit press");
        ItemStack genuine = assertMakes(helper, Kind.COMPOUND_COMPRESSOR,
                List.of(stack(helper, "pill_binder"), stack(helper, "oxycodone")), "perc_30");
        helper.assertFalse(genuine.has(PSDataComponents.PILL_CONTENTS), "the genuine press makes a PERC-30 without pill contents");
        helper.succeed();
    }

    /** With {@code riftSaltDropChance} 1, a reality rift that finishes closing drops rift salt. */
    static void closingRiftDropsSalt(GameTestHelper helper) {
        Item salt = item(helper, "rift_salt");
        SubstanceConfig substances = OrangeSunshine.getConfig().balancing.substances;
        float chance = substances.riftSaltDropChance;
        substances.riftSaltDropChance = 1f;
        try {
            RealityRiftEntity rift = PSEntities.REALITY_RIFT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
            if (rift == null) {
                throw helper.assertionException("cannot create a reality rift");
            }
            rift.setPos(helper.absoluteVec(Vec3.atCenterOf(RIFT_POS)));
            helper.getLevel().addFreshEntity(rift);
            rift.setRiftClosing(true);
            for (int i = 0; i < RIFT_TICKS && !rift.isRemoved(); i++) {
                rift.tick();
            }
            helper.assertTrue(rift.isRemoved(), "the closing rift is gone after " + RIFT_TICKS + " ticks");
            helper.assertItemEntityPresent(salt, RIFT_POS, 2);
        } finally {
            substances.riftSaltDropChance = chance;
            helper.killAllEntitiesOfClass(ItemEntity.class);
        }
        helper.succeed();
    }

    /**
     * Ruling P3-R36: {@code sunshine_spirit_wheat} takes wheat mash that went through exactly one
     * distillery pass. Fully fermented wheat goes into a real distillery that faces a flask. The
     * distillery runs until its tank holds wheat at distillation 1, which a wooden mug takes out.
     * The mug before the pass does not make the spirit, the mug after it does, through the recipe
     * manager, with a glass bottle.
     */
    static void distilledWheatMakesSunshineSpirit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(DISTILLERY_POS, PSBlocks.DISTILLERY.defaultBlockState().setValue(DistilleryBlock.FACING, Direction.EAST));
        helper.setBlock(DISTILLERY_POS.east(), PSBlocks.FLASK);
        if (!(level.getBlockEntity(helper.absolutePos(DISTILLERY_POS)) instanceof DistilleryBlockEntity distillery)) {
            throw helper.assertionException("the distillery has no DistilleryBlockEntity");
        }
        MutableFluidContainer mash = MutableFluidContainer.of(new ItemStack(Items.BUCKET)).withFluid(PSFluids.WHEAT).withLevel(FluidVolumes.BUCKET);
        AlcoholicFluid.FERMENTATION.set(mash, AlcoholicFluid.FERMENTATION_STEPS);
        ItemStack fermented = mash.asStack();
        helper.assertTrue(spirit(level, new ItemStack(Items.GLASS_BOTTLE), mug(fermented)).isEmpty(),
                "a mug of undistilled fermented wheat does not make sunshine_spirit");

        distillery.getTank(Direction.UP).deposit(fermented);
        Resovoir tank = distillery.getTank(Direction.DOWN);
        for (int i = 0; i < DISTILLERY_TICKS && AlcoholicFluid.DISTILLATION.get(tank.getContents()) < 1; i++) {
            distillery.tick(level);
            if (distillery.getTimeNeeded() > 0) {
                distillery.setTimeProcessed(distillery.getTimeNeeded());
            }
        }
        helper.assertTrue(tank.getFluidType() == PSFluids.WHEAT && AlcoholicFluid.DISTILLATION.get(tank.getContents()) == 1,
                "the distillery tank holds wheat at distillation 1 after one pass, holds " + tank.getFluidType().getId() + " " + tank.getContents().getAttributes());
        ItemStack distilledMug = tank.drain(FluidVolumes.MUG, new ItemStack(PSItems.WOODEN_MUG));
        helper.assertTrue(FluidContainer.of(distilledMug).getFluid(distilledMug) == PSFluids.WHEAT,
                "the wooden mug takes the distilled wheat out of the distillery, got " + distilledMug + " " + FluidContainer.getCustomData(distilledMug));

        Optional<Identifier> recipe = spirit(level, new ItemStack(Items.GLASS_BOTTLE), distilledMug);
        helper.assertTrue(recipe.isPresent() && recipe.get().equals(OrangeSunshine.id("sunshine_spirit_wheat")),
                "a glass bottle and the mug of distilled wheat make orangesunshine:sunshine_spirit_wheat, the recipe manager returns " + recipe);
        CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.GLASS_BOTTLE), distilledMug));
        ItemStack result = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(holder -> holder.value().assemble(input, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
        helper.assertTrue(result.is(item(helper, "sunshine_spirit")), "the recipe assembles sunshine_spirit, got " + result);
        RegistryCoverageTests.clearArea(helper);
        helper.succeed();
    }

    /**
     * Final review B I-1: every sunshine_spirit recipe takes one glass bottle of distilled mash
     * ({@link FluidVolumes#GLASS_BOTTLE}), so one bucket gives 8 spirits, and each craft drains that
     * much from the container.
     */
    static void sunshineSpiritYieldPerBucket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int expected = FluidVolumes.BUCKET / FluidVolumes.GLASS_BOTTLE;
        for (SimpleFluid fluid : List.of(PSFluids.WHEAT, PSFluids.POTATO, PSFluids.SUGAR_CANE)) {
            MutableFluidContainer mash = MutableFluidContainer.of(new ItemStack(Items.BUCKET)).withFluid(fluid).withLevel(FluidVolumes.BUCKET);
            AlcoholicFluid.FERMENTATION.set(mash, AlcoholicFluid.FERMENTATION_STEPS);
            AlcoholicFluid.DISTILLATION.set(mash, 1);
            ItemStack bucket = mash.asStack();
            int crafted = 0;
            for (int i = 0; i <= FluidVolumes.BUCKET; i++) {
                CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.GLASS_BOTTLE), bucket));
                var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
                if (recipe.isEmpty()) {
                    break;
                }
                int before = FluidContainer.of(bucket).getLevel(bucket);
                ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
                helper.assertTrue(result.is(item(helper, "sunshine_spirit")), fluid.getId() + ": the recipe assembles sunshine_spirit, got " + result);
                bucket = recipe.get().value().getRemainingItems(input).get(1);
                int after = bucket.isEmpty() ? 0 : FluidContainer.of(bucket).getLevel(bucket);
                helper.assertValueEqual(FluidVolumes.GLASS_BOTTLE, before - after, fluid.getId() + ": fluid drained by craft " + (crafted + 1));
                crafted++;
            }
            helper.assertValueEqual(expected, crafted, fluid.getId() + ": sunshine_spirit from one bucket");
        }
        helper.succeed();
    }

    /**
     * Plan 3 final fix wave re-review: one lsa_blotter takes one glass bottle of morning glory extract
     * ({@link FluidVolumes#GLASS_BOTTLE}), so a filled glass bottle gives 1 blotter, a wooden mug 4 and
     * a filled bucket 8. Each craft drains that much, and the last craft returns the empty container.
     */
    static void lsaBlotterYieldPerContainer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Item> containers = List.of(Items.GLASS_BOTTLE, PSItems.WOODEN_MUG, Items.BUCKET);
        List<Integer> volumes = List.of(FluidVolumes.GLASS_BOTTLE, FluidVolumes.MUG, FluidVolumes.BUCKET);
        for (int c = 0; c < containers.size(); c++) {
            Item container = containers.get(c);
            int volume = volumes.get(c);
            MutableFluidContainer extract = MutableFluidContainer.of(new ItemStack(container))
                    .withFluid(PSFluids.MORNING_GLORY_EXTRACT).withLevel(volume);
            ChemicalExtractFluid.DISTILLATION.set(extract, 2);
            ItemStack held = extract.asStack();
            String name = BuiltInRegistries.ITEM.getKey(container).toString();
            int crafted = 0;
            for (int i = 0; i <= volume; i++) {
                CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.PAPER), held));
                var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
                if (recipe.isEmpty()) {
                    break;
                }
                int before = FluidContainer.of(held).getLevel(held);
                ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
                helper.assertTrue(result.is(item(helper, "lsa_blotter")), name + ": the recipe assembles lsa_blotter, got " + result);
                held = recipe.get().value().getRemainingItems(input).get(1);
                int after = held.isEmpty() ? 0 : FluidContainer.of(held).getLevel(held);
                helper.assertValueEqual(FluidVolumes.GLASS_BOTTLE, before - after, name + ": extract drained by craft " + (crafted + 1));
                crafted++;
            }
            helper.assertValueEqual(volume / FluidVolumes.GLASS_BOTTLE, crafted, name + ": lsa_blotter from one container");
            helper.assertTrue(!held.isEmpty() && FluidContainer.of(held).getLevel(held) == 0,
                    name + ": the container comes back empty after the last craft, got " + held);
        }
        helper.succeed();
    }

    /** A wooden mug filled from {@code source}, keeping its fluid attributes. */
    private static ItemStack mug(ItemStack source) {
        MutableFluidContainer from = MutableFluidContainer.of(source);
        return MutableFluidContainer.of(new ItemStack(PSItems.WOODEN_MUG)).withFluid(from.getFluid())
                .withAttributes(from.getAttributes()).withLevel(FluidVolumes.MUG).asStack();
    }

    /** The id of the crafting recipe that the recipe manager returns for a glass bottle and {@code cup}, if any. */
    private static Optional<Identifier> spirit(ServerLevel level, ItemStack bottle, ItemStack cup) {
        CraftingInput input = CraftingInput.of(2, 1, List.of(bottle, cup));
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(holder -> holder.id().identifier());
    }

    /** Feature spec 5.2: the 25B blotter is named {@code 25B Blotter} and its tooltip reads {@code Bitter. Numbs the tongue.} */
    static void nbomeBlotterTooltipIsBitter(GameTestHelper helper) {
        ItemStack tab = new ItemStack(item(helper, "nbome_blotter"));
        List<Component> lines = tab.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
        helper.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().equals(NBOME_TOOLTIP_KEY)), "the nbome_blotter tooltip has " + NBOME_TOOLTIP_KEY + ": " + lines);
        JsonObject lang = RegistryCoverageTests.readModJson("assets/orangesunshine/lang/en_us.json")
                .orElseThrow(() -> helper.assertionException("lang/en_us.json is missing")).getAsJsonObject();
        helper.assertValueEqual(NBOME_TOOLTIP_TEXT, lang.has(NBOME_TOOLTIP_KEY) ? lang.get(NBOME_TOOLTIP_KEY).getAsString() : null, NBOME_TOOLTIP_KEY);
        helper.assertValueEqual("25B Blotter", lang.has("item.orangesunshine.nbome_blotter")
                ? lang.get("item.orangesunshine.nbome_blotter").getAsString() : null, "item.orangesunshine.nbome_blotter");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------

    private static ItemStack assertMakes(GameTestHelper helper, Kind kind, List<ItemStack> inputs, String output) {
        ItemStack result = make(helper.getLevel(), kind, inputs)
                .orElseThrow(() -> helper.assertionException(kind + " " + inputs + " matches no recipe, expected " + output));
        helper.assertTrue(result.is(item(helper, output)), kind + " " + inputs + " made " + result + ", expected " + output);
        return result;
    }

    /** The result of the recipe that the machine or grid of {@code kind} finds for the inputs. */
    private static Optional<ItemStack> make(ServerLevel level, Kind kind, List<ItemStack> inputs) {
        return switch (kind) {
            case CRAFTING -> make(level, RecipeType.CRAFTING, CraftingInput.of(inputs.size(), 1, inputs));
            case DRYING -> make(level, PSRecipes.DRYING_TYPE, CraftingInput.of(3, 3, Collections.nCopies(9, inputs.get(0))));
            case MORTAR_PESTLE -> make(level, PSRecipes.MORTAR_PESTLE_TYPE, new SingleRecipeInput(inputs.get(0)));
            case MIXING -> make(level, PSRecipes.MIXING_TABLE_TYPE, new MachineInput(inputs));
            case COMPOUND_EXTRACTOR -> make(level, PSRecipes.COMPOUND_EXTRACTOR_TYPE, new MachineInput(inputs));
            case COMPOUND_COMPRESSOR -> make(level, PSRecipes.COMPOUND_COMPRESSOR_TYPE, new MachineInput(inputs));
            case BUNSEN_BURNER -> make(level, PSRecipes.BUNSEN_BURNER_TYPE, new MachineInput(inputs));
            case TRAY -> make(level, PSRecipes.TRAY_TYPE, new MachineInput(inputs));
        };
    }

    private static <I extends RecipeInput, T extends Recipe<I>> Optional<ItemStack> make(ServerLevel level, RecipeType<T> type, I input) {
        return level.getServer().getRecipeManager().getRecipeFor(type, input, level)
                .map(holder -> holder.value().assemble(input, level.registryAccess()));
    }

    private static List<ItemStack> with(List<ItemStack> base, ItemStack extra) {
        List<ItemStack> out = new ArrayList<>(base);
        out.add(extra);
        return out;
    }

    /**
     * One item of {@code id}: a mod item path, a {@code minecraft:} item, or {@code fluid:<path>},
     * a wooden mug of that mod fluid distilled once.
     */
    private static ItemStack stack(GameTestHelper helper, String id) {
        if (id.startsWith("fluid:")) {
            SimpleFluid fluid = SimpleFluid.byId(OrangeSunshine.id(id.substring("fluid:".length())));
            ItemStack mug = new ItemStack(PSItems.WOODEN_MUG);
            ItemStack filled = FluidContainer.of(mug).toMutable(mug).withFluid(fluid).withLevel(Integer.MAX_VALUE).asStack();
            return AlcoholicFluid.DISTILLATION.set(filled, 1);
        }
        if (id.startsWith("minecraft:")) {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
        }
        return new ItemStack(item(helper, id));
    }

    private static Item item(GameTestHelper helper, String path) {
        return BuiltInRegistries.ITEM.getOptional(OrangeSunshine.id(path))
                .orElseThrow(() -> helper.assertionException("item orangesunshine:" + path + " is not registered"));
    }
}
