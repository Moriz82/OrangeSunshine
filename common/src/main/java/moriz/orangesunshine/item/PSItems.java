package moriz.orangesunshine.item;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.DistilleryBlockEntity;
import moriz.orangesunshine.block.entity.FlaskBlockEntity;
import moriz.orangesunshine.chemistry.CompoundItem;
import moriz.orangesunshine.chemistry.EdibleCompoundItem;
import moriz.orangesunshine.chemistry.MatterState;
import moriz.orangesunshine.chemistry.MixtureItem;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.fluid.ConsumableFluid;
import moriz.orangesunshine.fluid.FluidVolumes;
import moriz.orangesunshine.util.MathUtils;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.BoatDispenseItemBehavior;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.DispenserBlock;

import org.joml.Vector3f;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.entity.drug.influence.HarmoniumDrugInfluence;

import java.util.Map;
import java.util.function.Supplier;

public interface PSItems {
    
    //<editor-fold desc="PLANTS">
    ////////////////////////////////////////////// PLANTS //////////////////////////////////////////////

    ////////////////////////// ALCOHOL /////////////////////////////
    Item WINE_GRAPES = register("wine_grapes", new WineGrapesItem(new Item.Properties().setId(itemKey("wine_grapes")).food(
            new FoodProperties.Builder().nutrition(1).saturationModifier(0.5F).build()
    ), 15));

    ////////////////////////// COFFEE /////////////////////////////
    Item COFFEA_CHERRIES = register("coffea_cherries", new BlockItem(PSBlocks.COFFEA, new Item.Properties().setId(itemKey("coffea_cherries"))));
    Item COFFEE_BEANS = register("coffee_beans", new EdibleItem(new Item.Properties().setId(itemKey("coffee_beans")).food(EdibleItem.NON_FILLING_EDIBLE)));

    ////////////////////////// PEYOTE /////////////////////////////
    Item PEYOTE = register("peyote", new EdibleItem(new Item.Properties().setId(itemKey("peyote")).food(EdibleItem.NON_FILLING_EDIBLE)));
    Item PEYOTE_SEEDS = register("peyote_seeds", PSBlocks.PEYOTE_PLANT);
    Item DRIED_PEYOTE = register("dried_peyote", new EdibleItem(
            new Item.Properties().setId(itemKey("dried_peyote")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// WEED /////////////////////////////
    Item WEED_SEEDS = register("weed_seeds", new BlockItem(PSBlocks.WEED, new Item.Properties().setId(itemKey("weed_seeds"))));
    Item WEED_LEAF = register("weed_leaf");
    Item WEED_BUD = register("weed_bud");
    Item DRIED_WEED_LEAF = register("dried_weed_leaf");
    Item DRIED_WEED_BUD = register("dried_weed_bud");
    Item WEED_EXTRACT = register("weed_extract", new EdibleItem(new Item.Properties().setId(itemKey("weed_extract")).food(EdibleItem.NON_FILLING_EDIBLE)));

    ////////////////////////// LSD / LSA /////////////////////////////
    Item MORNING_GLORY = register("morning_glory");
    Item ERGOROT_INFECTED_WHEAT = register("ergorot_infected_wheat");
    Item ERGOT_POWDER = register("ergot_powder");
    Item RYE = register("rye");
    Item RYE_SEED = register("rye_seed", PSBlocks.RYE_CROP);
    Item MORNING_GLORY_SEEDS = register("morning_glory_seeds", new BlockItem(PSBlocks.MORNING_GLORY, new Item.Properties().setId(itemKey("morning_glory_seeds"))));

    ////////////////////////// HOP /////////////////////////////
    Item HOP_CONES = register("hop_cones");
    Item HOP_SEEDS = register("hop_seeds", new BlockItem(PSBlocks.HOP, new Item.Properties().setId(itemKey("hop_seeds"))));

    ////////////////////////// COKE /////////////////////////////
    Item COCA_SEEDS = register("coca_seeds", new BlockItem(PSBlocks.COCA, new Item.Properties().setId(itemKey("coca_seeds"))));
    Item COCA_LEAF = register("coca_leaf");
    Item DRIED_COCA_LEAVES = register("dried_coca_leaves", new EdibleItem(new Item.Properties().setId(itemKey("dried_coca_leaves")).food(EdibleItem.NON_FILLING_EDIBLE)));

    ////////////////////////// JIMSONWEED /////////////////////////////
    Item JIMSONWEED_SEEDS = register("jimsonweed_seeds", new BlockItem(PSBlocks.JIMSONWEEED, new Item.Properties().setId(itemKey("jimsonweed_seeds"))));
    Item JIMSONWEED_SEED_POD = register("jimsonweed_seed_pod");
    Item JIMSONWEED_LEAF = register("jimsonweed_leaf");
    Item DRIED_JIMSONWEED_LEAF = register("dried_jimsonweed_leaf");
    ////////////////////////// TOMATO /////////////////////////////
    Item TOMATO_SEEDS = register("tomato_seeds", new BlockItem(PSBlocks.TOMATOES, new Item.Properties().setId(itemKey("tomato_seeds"))));
    Item TOMATO = register("tomato", new Item(new Item.Properties().setId(itemKey("tomato")).food(EdibleItem.TOMATO)));
    Item TOMATO_LEAF = register("tomato_leaf");
    ////////////////////////// BELLADONNA /////////////////////////////
    Item BELLADONNA_SEEDS = register("belladonna_seeds", new BlockItem(PSBlocks.BELLADONNA, new Item.Properties().setId(itemKey("belladonna_seeds"))));
    Item BELLADONNA_LEAF = register("belladonna_leaf");
    Item DRIED_BELLADONNA_LEAF = register("dried_belladonna_leaf");
    Item BELLADONNA_BERRIES = register("belladonna_berries", new EdibleItem(
            new Item.Properties().setId(itemKey("belladonna_berries")).food(new FoodProperties.Builder().nutrition(1).saturationModifier(1.5F).alwaysEdible().build())
    ));
    ////////////////////////// AGAVE /////////////////////////////
    Item AGAVE_LEAF = register("agave_leaf", new BlockItem(PSBlocks.AGAVE_PLANT, new Item.Properties().setId(itemKey("agave_leaf"))));

    ////////////////////////// PSYCHEDELICS /////////////////////////////
    Item DMT = register("dmt");
    Item DMT_5_MEO = register("dmt_5_meo");
    Item AYAHUASCA = register("ayahuasca", new EdibleItem(new Item.Properties().setId(itemKey("ayahuasca")).food(EdibleItem.NON_FILLING_EDIBLE, Consumables.DEFAULT_DRINK).usingConvertsTo(Items.BOWL)));
    Item AYAHUASCA_BLOCK = register("ayahuasca_block", PSBlocks.AYAHUASCA);
    Item SAN_PEDRO = register("san_pedro", new EdibleItem(
            new Item.Properties().setId(itemKey("san_pedro")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item SAN_PEDRO_SEEDS = register("san_pedro_seeds", new BlockItem(PSBlocks.SAN_PEDRO_BLOCK, new Item.Properties().setId(itemKey("san_pedro_seeds"))));

    ////////////////////////// SALVIA /////////////////////////////
    Item SALVIA_SEEDS = register("salvia_seeds", new BlockItem(PSBlocks.SALVIA, new Item.Properties().setId(itemKey("salvia_seeds"))));
    Item SALVIA_LEAVES = register("salvia_leaves", new EdibleItem(new Item.Properties().setId(itemKey("salvia_leaves")).food(EdibleItem.NON_FILLING_EDIBLE)));
    Item DRIED_SALVIA = register("dried_salvia");
    Item SALVIA_EXTRACT = register("salvia_extract", new SmokeableItem(
            new Item.Properties().setId(itemKey("salvia_extract")), 2, new Vector3f(0.4F, 0.7F, 0.3F)
    ));

    ////////////////////////// KAVA /////////////////////////////
    Item KAVA_ROOT = register("kava_root", new EdibleItem(
            new Item.Properties().setId(itemKey("kava_root")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// KRATOM /////////////////////////////
    Item KRATOM_SEEDS = register("kratom_seeds", new BlockItem(PSBlocks.KRATOM, new Item.Properties().setId(itemKey("kratom_seeds"))));
    Item KRATOM_LEAVES = register("kratom_leaves");
    Item DRIED_KRATOM = register("dried_kratom");
    Item KRATOM_POWDER = register("kratom_powder", new EdibleItem(
            new Item.Properties().setId(itemKey("kratom_powder")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    //</editor-fold>
    
    //<editor-fold desc="CRAFT-ABLE DRUGS">
    ////////////////////////////////////////////// CRAFT-ABLE DRUGS //////////////////////////////////////////////

    ////////////////////////// WEED /////////////////////////////
    Item HASH_MUFFIN = register("hash_muffin", new EdibleItem(
            new Item.Properties().setId(itemKey("hash_muffin")).food(EdibleItem.HAS_MUFFIN)
    ));

    ////////////////////////// MUSHROOMS /////////////////////////////

    // Placeable and edible, like sweet berries (feature spec judgment call 6).
    Item BROWN_SHROOMS = register("brown_shrooms", new EdibleBlockItem(PSBlocks.BROWN_SHROOMS,
            new Item.Properties().setId(itemKey("brown_shrooms")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item RED_SHROOMS = register("red_shrooms", new EdibleBlockItem(PSBlocks.RED_SHROOMS,
            new Item.Properties().setId(itemKey("red_shrooms")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item MUSHROOM_CUBENSIS = register("mushroom_cubensis", new EdibleBlockItem(PSBlocks.MUSHROOM_CUBENSIS,
            new Item.Properties().setId(itemKey("mushroom_cubensis")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item PSILOCYBIN = register("psilocybin", new EdibleItem(
            new Item.Properties().setId(itemKey("psilocybin")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// TOBACCO /////////////////////////////

    Item TOBACCO_LEAVES = register("tobacco");
    Item TOBACCO_SEEDS = register("tobacco_seeds", new BlockItem(PSBlocks.TOBACCO_PLANT, new Item.Properties().setId(itemKey("tobacco_seeds"))));
    Item DRIED_TOBACCO = register("dried_tobacco");

    ////////////////////////// COKE /////////////////////////////

    Item COCAINE_POWDER = register("cocaine_powder", new CocainePowderItem(
            new Item.Properties().setId(itemKey("cocaine_powder")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item COCAINE_DUST = register("cocaine_dust", new CocainePowderItem(
            new Item.Properties().setId(itemKey("cocaine_dust")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item COCAINE_ROCK = register("cocaine_rock");
    Item COCA_MULCH = register("coca_mulch");

    ////////////////////////// AMPHETAMINES /////////////////////////////
    Item MDMA = register("mdma", new EdibleItem(
            new Item.Properties().setId(itemKey("mdma")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item MDA = register("mda", new EdibleItem(
            new Item.Properties().setId(itemKey("mda")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item PMA = register("pma", new EdibleItem(
            new Item.Properties().setId(itemKey("pma")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// DISSOCIATIVES /////////////////////////////
    Item KETAMINE_POWDER = register("ketamine_powder", new CocainePowderItem(
            new Item.Properties().setId(itemKey("ketamine_powder")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item KETAMINE_VIAL = register("ketamine_vial", new EdibleItem(
            new Item.Properties().setId(itemKey("ketamine_vial")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// PHENETHYLAMINES /////////////////////////////
    Item TWO_CB = register("two_cb", new EdibleItem(
            new Item.Properties().setId(itemKey("two_cb")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// OPIATES /////////////////////////////
    Item CODEINE = register("codeine", new EdibleItem(
            new Item.Properties().setId(itemKey("codeine")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item MORPHINE_BOTTLE = register("morphine_bottle", new EdibleItem(
            new Item.Properties().setId(itemKey("morphine_bottle")).food(EdibleItem.NON_FILLING_EDIBLE),
            ItemUseAnimation.DRINK
    ));
    Item OPIUM_BOTTLE_0 = register("opium_bottle_0");
    Item OPIUM_BOTTLE_1 = register("opium_bottle_1");
    Item OPIUM_BOTTLE_2 = register("opium_bottle_2");
    Item OPIUM_BOTTLE_3 = register("opium_bottle_3", new EdibleItem(
            new Item.Properties().setId(itemKey("opium_bottle_3")).food(EdibleItem.NON_FILLING_EDIBLE),
            ItemUseAnimation.DRINK
    ));

    ////////////////////////// LATTICE /////////////////////////////

    Item LATTICE = register("lattice", PSBlocks.LATTICE);
    Item WINE_GRAPE_LATTICE = register("wine_grape_lattice", PSBlocks.WINE_GRAPE_LATTICE);
    Item MORNING_GLORY_LATTICE = register("morning_glory_lattice", PSBlocks.MORNING_GLORY_LATTICE);

    ////////////////////////// OTHER /////////////////////////////
    HarmoniumItem HARMONIUM = register("harmonium", new HarmoniumItem(new Item.Properties().setId(itemKey("harmonium"))));
    Item BLOTTER = register("blotter");
    /** FS 6.1: a blank perforated sheet of 16 tabs, printed into a {@link BlotterSheetItem} in the crafting grid. */
    Item BLOTTER_SHEET = register("blotter_sheet");
    Item ROLLING_PAPER = register("rolling_paper");
    Item JOLLY_RANCHER = register("jolly_rancher", new EdibleItem(
            new Item.Properties().setId(itemKey("jolly_rancher")).food(EdibleItem.NON_FILLING_EDIBLE),
            new DrugInfluence(DrugType.SUGAR, DrugInfluence.DelayType.INGESTED, 0.005, 0.003, 0.05f)
    ));

    Item NALOXONE = register("naloxone", new DrugClearItem(new Item.Properties().setId(itemKey("naloxone")).food(EdibleItem.NON_FILLING_EDIBLE), ItemUseAnimation.BOW, 1));
    Item FUROSEMIDE = register("furosemide", new DrugClearItem(new Item.Properties().setId(itemKey("furosemide")).food(EdibleItem.NON_FILLING_EDIBLE), ItemUseAnimation.BOW, 1));
    /** FS 6 {@code perc_30}: an oxycodone pill that may be counterfeit (FS 4.7). The compound compressor presses it (Plan 3 Task 11); its trades and loot come in Plan 3 Tasks 14 and 13. */
    Item PERC_30 = register("perc_30", new PillItem(new Item.Properties().setId(itemKey("perc_30")).food(EdibleItem.NON_FILLING_EDIBLE)));

    //</editor-fold>

    //<editor-fold desc="LSD / LSA">
    Item LSA_BLOTTER = register("lsa_blotter", new EdibleItem(
            new Item.Properties().setId(itemKey("lsa_blotter")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item LSD_BLOTTER = register("lsd_blotter", new EdibleItem(
            new Item.Properties().setId(itemKey("lsd_blotter")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item ORANGESUNSINE_BLOTTER = register("orangesunshine_blotter", new EdibleItem(
            new Item.Properties().setId(itemKey("orangesunshine_blotter")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    /** FS 6.1: printed sheets tear into single tabs with sneak + use. */
    Item LSD_BLOTTER_SHEET = registerBlotterSheet("lsd_blotter_sheet", () -> PSItems.LSD_BLOTTER);
    Item ORANGESUNSHINE_BLOTTER_SHEET = registerBlotterSheet("orangesunshine_blotter_sheet", () -> PSItems.ORANGESUNSINE_BLOTTER);
    Item DRIED_BROWN_SHROOMS = register("dried_brown_shrooms", new EdibleItem(
            new Item.Properties().setId(itemKey("dried_brown_shrooms")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item DRIED_RED_SHROOMS = register("dried_red_shrooms", new EdibleItem(
            new Item.Properties().setId(itemKey("dried_red_shrooms")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    //</editor-fold>

    //<editor-fold desc="CHEMISTRY COMPOUNDS / SOLUTIONS">

    EdibleCompoundItem LSD_BOTTLE = register("lsd_bottle", new EdibleCompoundItem("lsd_bottle", MatterState.VIAL,
            Map.of(
                    "C",20,
                    "H", 25,
                    "N",3,
                    "O",1
            ),
            "FFA021BF"));
    EdibleCompoundItem ORANGESUNSHINE_BOTTLE = register("orangesunshine_bottle", new EdibleCompoundItem("orangesunshine_bottle", MatterState.VIAL,
            Map.of(
                    "C",22,
                    "H", 27,
                    "N",3,
                    "O",2
            ),
            "fa8405"));
    CompoundItem LYSERGIC_ACID = registerCompound(new CompoundItem("lysergic_acid", MatterState.VIAL,
            Map.of(
                    "C",16,
                    "H", 16,
                    "N",2,
                    "O",2
            ),
            "e802e0"));

    MixtureItem ETH_HCL = registerMixture(new MixtureItem("eth_hcl", MatterState.BEAKER,
            Map.of(
                    "Ethanol",1,
                    "HCL", 1
            ), "9c938a"));
    MixtureItem DEFAT_ERGOT = registerMixture(new MixtureItem("defat_ergot", MatterState.BEAKER,
            Map.of(
                    "Ergot",1,
                    "Ethanol HCL", 1
            ), "524940"));
    MixtureItem ERGOT_ALKALOIDS = registerMixture(new MixtureItem("ergot_alkaloids", MatterState.BEAKER,
            Map.of(
                    "Ergot Alkaloids",1,
                    "Ethanol HCL", 1
            ),
            "453627"));
    MixtureItem NEUTRAL_ERGOT_ALKALOIDS = registerMixture(new MixtureItem("neutral_ergot_alkaloids", MatterState.BEAKER,
            Map.of(
                    "Ergot Alkaloids",1,
                    "Ethanol HCL", 1,
                    "NaOH", 1
            ),
            "99a140"));
    MixtureItem ERGOPEPTINES = registerMixture(new MixtureItem("ergopeptines", MatterState.BEAKER,
            Map.of(
                    "Ergopeptines",1,
                    "Ethanol HCL", 1,
                    "NaOH", 1
            ),
            "f5df87"));
    Item ERGOPEPTINE_CRYSTALS = register("ergopeptine_crystals");
    MixtureItem DISSOLVED_ERGOPEPTINES = registerMixture(new MixtureItem("dissolved_ergopeptines", MatterState.BEAKER,
            Map.of(
                    "Ergopeptines",1,
                    "water", 1,
                    "Sulfuric Acid", 1
            ),
            "806a13"));
    MixtureItem DISSOLVED_ERGOPEPTINES_ACID = registerMixture(new MixtureItem("dissolved_ergopeptines_acid", MatterState.BEAKER,
            Map.of(
                    "Ergopeptines",1,
                    "Sulfuric Acid", 1
            ),
            "e8ba02"));
    //</editor-fold>

    //<editor-fold desc="DRINKING CONTAINERS">
    ////////////////////////////////////////////// DRINKING CONTAINERS //////////////////////////////////////////////

    DrinkableItem WOODEN_MUG = register("wooden_mug", new DrinkableItem(new Item.Properties().setId(itemKey("wooden_mug")), FluidVolumes.MUG, DrinkableItem.FLUID_PER_DRINKING, 32, ConsumableFluid.ConsumptionType.DRINK));
    DrinkableItem STONE_CUP = register("stone_cup", new DrinkableItem(new Item.Properties().setId(itemKey("stone_cup")), FluidVolumes.CUP, DrinkableItem.FLUID_PER_DRINKING, 32, ConsumableFluid.ConsumptionType.DRINK));
    DrinkableItem GLASS_CHALICE = register("glass_chalice", new DrinkableItem(new Item.Properties().setId(itemKey("glass_chalice")), FluidVolumes.CHALLICE, DrinkableItem.FLUID_PER_DRINKING, 32, ConsumableFluid.ConsumptionType.DRINK));
    DrinkableItem SHOT_GLASS = register("shot_glass", new DrinkableItem(new Item.Properties().setId(itemKey("shot_glass")), FluidVolumes.SHOT, DrinkableItem.FLUID_PER_DRINKING, 8, ConsumableFluid.ConsumptionType.DRINK));
    DrinkableItem BOTTLE = register("bottle", new BottleItem(new Item.Properties().setId(itemKey("bottle")), FluidVolumes.BOTTLE, DrinkableItem.FLUID_PER_DRINKING, ConsumableFluid.ConsumptionType.DRINK));
    //</editor-fold>

    //<editor-fold desc="ALC CONTAINERS">
    ////////////////////////////////////////////// ALCOHOL CONTAINERS //////////////////////////////////////////////

    FlaskItem OAK_BARREL = register("oak_barrel", new FlaskItem(PSBlocks.OAK_BARREL, new Item.Properties().setId(itemKey("oak_barrel")).stacksTo(16), FluidVolumes.BARREL));
    FlaskItem SPRUCE_BARREL = register("spruce_barrel", new FlaskItem(PSBlocks.SPRUCE_BARREL, new Item.Properties().setId(itemKey("spruce_barrel")).stacksTo(16), FluidVolumes.BARREL));
    FlaskItem BIRCH_BARREL = register("birch_barrel", new FlaskItem(PSBlocks.BIRCH_BARREL, new Item.Properties().setId(itemKey("birch_barrel")).stacksTo(16), FluidVolumes.BARREL));
    FlaskItem JUNGLE_BARREL = register("jungle_barrel", new FlaskItem(PSBlocks.JUNGLE_BARREL, new Item.Properties().setId(itemKey("jungle_barrel")).stacksTo(16), FluidVolumes.BARREL));
    FlaskItem ACACIA_BARREL = register("acacia_barrel", new FlaskItem(PSBlocks.ACACIA_BARREL, new Item.Properties().setId(itemKey("acacia_barrel")).stacksTo(16), FluidVolumes.BARREL));
    FlaskItem DARK_OAK_BARREL = register("dark_oak_barrel", new FlaskItem(PSBlocks.DARK_OAK_BARREL, new Item.Properties().setId(itemKey("dark_oak_barrel")).stacksTo(16), FluidVolumes.BARREL));
    //</editor-fold>

    //<editor-fold desc="WOOD ITEMS">
    ////////////////////////////////////////////// WOOD ITEMS //////////////////////////////////////////////
    Item JUNIPER_LEAVES = register("juniper_leaves", PSBlocks.JUNIPER_LEAVES);
    Item FRUITING_JUNIPER_LEAVES = register("fruiting_juniper_leaves", PSBlocks.FRUITING_JUNIPER_LEAVES);
    Item JUNIPER_LOG = register("juniper_log", PSBlocks.JUNIPER_LOG);
    Item JUNIPER_WOOD = register("juniper_wood", PSBlocks.JUNIPER_WOOD);
    Item STRIPPED_JUNIPER_LOG = register("stripped_juniper_log", PSBlocks.STRIPPED_JUNIPER_LOG);
    Item STRIPPED_JUNIPER_WOOD = register("stripped_juniper_wood", PSBlocks.STRIPPED_JUNIPER_WOOD);
    Item JUNIPER_BERRIES = register("juniper_berries", new SpecialFoodItem(
            new Item.Properties().setId(itemKey("juniper_berries")).food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.5F).build()), 15
    ));
    Item JUNIPER_SAPLING = register("juniper_sapling", PSBlocks.JUNIPER_SAPLING);
    Item JUNIPER_PLANKS = register("juniper_planks", PSBlocks.JUNIPER_PLANKS);
    Item JUNIPER_STAIRS = register("juniper_stairs", PSBlocks.JUNIPER_STAIRS);
    Item JUNIPER_SIGN = register("juniper_sign", new SignItem(PSBlocks.JUNIPER_SIGN, PSBlocks.JUNIPER_WALL_SIGN, new Item.Properties().setId(itemKey("juniper_sign")).stacksTo(16)));
    Item JUNIPER_DOOR = register("juniper_door", PSBlocks.JUNIPER_DOOR);
    Item JUNIPER_HANGING_SIGN = register("juniper_hanging_sign", new HangingSignItem(PSBlocks.JUNIPER_HANGING_SIGN, PSBlocks.JUNIPER_WALL_HANGING_SIGN, new Item.Properties().setId(itemKey("juniper_hanging_sign")).stacksTo(16)));
    Item JUNIPER_PRESSURE_PLATE = register("juniper_pressure_plate", PSBlocks.JUNIPER_PRESSURE_PLATE);
    Item JUNIPER_FENCE = register("juniper_fence", PSBlocks.JUNIPER_FENCE);
    Item JUNIPER_TRAPDOOR = register("juniper_trapdoor", PSBlocks.JUNIPER_TRAPDOOR);
    Item JUNIPER_FENCE_GATE = register("juniper_fence_gate", PSBlocks.JUNIPER_FENCE_GATE);
    Item JUNIPER_BUTTON = register("juniper_button", PSBlocks.JUNIPER_BUTTON);
    Item JUNIPER_SLAB = register("juniper_slab", PSBlocks.JUNIPER_SLAB);
    Item JUNIPER_BOAT = register("juniper_boat", new BoatItem(PSEntities.JUNIPER_BOAT, new Item.Properties().setId(itemKey("juniper_boat")).stacksTo(1)));
    Item JUNIPER_CHEST_BOAT = register("juniper_chest_boat", new BoatItem(PSEntities.JUNIPER_CHEST_BOAT, new Item.Properties().setId(itemKey("juniper_chest_boat")).stacksTo(1)));
    //</editor-fold>

    //<editor-fold desc="PROCESSING TABLES">
    ////////////////////////////////////////////// PROCESSING TABLES //////////////////////////////////////////////

    ////////////////////////// ALCOHOL /////////////////////////////
    FlaskItem MASH_TUB = register("mash_tub", new MashTubItem(PSBlocks.MASH_TUB, new Item.Properties().setId(itemKey("mash_tub")).stacksTo(16), FluidVolumes.VAT));
    Item BOTTLE_RACK = register("bottle_rack", PSBlocks.BOTTLE_RACK);
    FlaskItem FLASK = register("flask", new FlaskItem(PSBlocks.FLASK, new Item.Properties().setId(itemKey("flask")).stacksTo(16), FlaskBlockEntity.FLASK_CAPACITY));
    FlaskItem DISTILLERY = register("distillery", new FlaskItem(PSBlocks.DISTILLERY, new Item.Properties().setId(itemKey("distillery")).stacksTo(16), DistilleryBlockEntity.DISTILLERY_CAPACITY));

    ////////////////////////// DRYING /////////////////////////////
    Item DRYING_TABLE = register("drying_table", PSBlocks.DRYING_TABLE);

    ////////////////////////// MISC /////////////////////////////
    Item TRAY = register("tray", PSBlocks.TRAY);
    Item BUNSEN_BURNER = register("bunsen_burner", PSBlocks.BUNSEN_BURNER);

    Item OBSIDIAN_BOTTLE = register("obsidian_bottle", new Item(new Item.Properties().setId(itemKey("obsidian_bottle")).stacksTo(16)));
    Item OBSIDIAN_DUST = register("obsidian_dust", new CocainePowderItem(
            new Item.Properties().setId(itemKey("obsidian_dust")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    //</editor-fold>

    //<editor-fold desc="SMOKE-ABLES">
    ////////////////////////////////////////////// SMOKE-ABLES //////////////////////////////////////////////

    ////////////////////////// UNIVERSAL /////////////////////////////

    // FS 4.2: the off-hand substances of the devices come from the substance files ("via" sources).
    // Only the game-only harmonium state (FS 4.8) keeps a legacy consumable.
    BongItem SMOKING_PIPE = register("smoking_pipe", new BongItem(new Item.Properties().setId(itemKey("smoking_pipe")).durability(50), false))
            .consumes(new BongItem.Consumable(HARMONIUM.getDefaultInstance(), stack -> new HarmoniumDrugInfluence(DrugInfluence.DelayType.INHALED, 0.04, 0.01, 0.65F, MathUtils.unpackRgb(HARMONIUM.getColor(stack)))));
    BongItem BONG = register("bong", new BongItem(new Item.Properties().setId(itemKey("bong")).durability(128), true))
            .consumes(new BongItem.Consumable(HARMONIUM.getDefaultInstance(), stack -> new HarmoniumDrugInfluence(DrugInfluence.DelayType.IMMEDIATE, 0.04, 0.01, 0.9F, MathUtils.unpackRgb(HARMONIUM.getColor(stack)))));
    BongItem RIG = register("rig", new BongItem(new Item.Properties().setId(itemKey("rig")).durability(128), true));

    ////////////////////////// TOBACCO /////////////////////////////
    SmokeableItem CIGARETTE = register("cigarette", new SmokeableItem(
            new Item.Properties().setId(itemKey("cigarette")).durability(1), 2, SmokeableItem.WHITE
    ));
    SmokeableItem CIGAR = register("cigar", new SmokeableItem(
            new Item.Properties().setId(itemKey("cigar")).durability(3), 4, new Vector3f(0.6F, 0.6F, 0.5F)
    ));

    ////////////////////////// WEED /////////////////////////////
    SmokeableItem WEED_JOINT = register("weed_joint", new SmokeableItem(
            new Item.Properties().setId(itemKey("weed_joint")).durability(2), 2, new Vector3f(0.9F, 0.9F, 0.9F)
    ));
    SmokeableItem CAKE_BAR = register("cake_bar", new SmokeableItem(
            new Item.Properties().setId(itemKey("cake_bar")).durability(3), 3, new Vector3f(0.7F, 0.6F, 0.45F)
    ));

    ////////////////////////// PSYCHE MISC /////////////////////////////
    Item PEYOTE_JOINT = register("peyote_joint", new SmokeableItem(
            new Item.Properties().setId(itemKey("peyote_joint")).durability(2), 2, new Vector3f(0.5F, 0.9F, 0.4F)
    ));

    ////////////////////////// OPIUM /////////////////////////////
    SmokeableItem OPIUM_PIPE = register("opium_pipe", new SmokeableItem(
            new Item.Properties().setId(itemKey("opium_pipe")).durability(4), 4, new Vector3f(0.3f, 0.25f, 0.15f)
    ));
    //</editor-fold>

    //<editor-fold desc="INJECTABLES">
    ////////////////////////////////////////////// INJECTABLES //////////////////////////////////////////////
    InjectableItem SYRINGE = register("syringe", new InjectableItem(new Item.Properties().setId(itemKey("syringe")), FluidVolumes.SYRINGE));
    //</editor-fold>

    //<editor-fold desc="MISC">

    Item SULFUR = register("sulfur");
    Item SULFUR_POWDER = register("sulfur_powder");
    Item SALT = register("salt");
    Item SALT_POWDER = register("salt_powder");
    Item MANGANESE_DIOXIDE = register("manganese_dioxide");
    Item MANGANESE_DIOXIDE_POWDER = register("manganese_dioxide_powder");
    Item PHOSPHORUS = register("phosphorus");
    RiftJarItem RIFT_JAR = register("rift_jar", new RiftJarItem(PSBlocks.RIFT_JAR, new Item.Properties().setId(itemKey("rift_jar"))));

    DrinkableItem FILLED_GLASS_BOTTLE = register("filled_glass_bottle", new ProxyDrinkableItem(Items.GLASS_BOTTLE, new Item.Properties().setId(itemKey("filled_glass_bottle")), FluidVolumes.GLASS_BOTTLE, ConsumableFluid.ConsumptionType.DRINK));
    FilledBucketItem FILLED_BUCKET = register("filled_bucket", new FilledBucketItem(new Item.Properties().setId(itemKey("filled_bucket")).stacksTo(1)));
    DrinkableItem FILLED_BOWL = register("filled_bowl", new ProxyDrinkableItem(Items.BOWL, new Item.Properties().setId(itemKey("filled_bowl")), FluidVolumes.BOWL, ConsumableFluid.ConsumptionType.DRINK));

    Item VOMIT = register("vomit", new Item(new Item.Properties().setId(itemKey("vomit"))));
    Item PAPER_BAG = register("paper_bag", new PaperBagItem(new Item.Properties().setId(itemKey("paper_bag"))));
    Item BAG_O_VOMIT = register("bag_o_vomit", new SuspiciousItem(new Item.Properties().setId(itemKey("bag_o_vomit"))
            .food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).alwaysEdible().build()
            ), SuspiciousItem.createForms(Items.COOKIE, Items.MUSHROOM_STEW, Items.GOLDEN_APPLE, Items.COOKED_BEEF, Items.COOKED_CHICKEN)));

    ////////////////////////// OTHER /////////////////////////////
    SmokeableItem SOURIN_AIR = register("sourin_air", new SmokeableItem(
            new Item.Properties().setId(itemKey("sourin_air")).durability(20), 1, new Vector3f(0.9F, 0.9F, 1.0F)
    ));
    Item COCAINE_SYRINGE = register("cocaine_syringe", new InjectableItem(new Item.Properties().setId(itemKey("cocaine_syringe")).stacksTo(1), FluidVolumes.SYRINGE));
    Item MORPHINE_SYRINGE = register("morphine_syringe", new InjectableItem(new Item.Properties().setId(itemKey("morphine_syringe")).stacksTo(1), FluidVolumes.SYRINGE));
    //</editor-fold>

    //<editor-fold desc="CHEMICAL INTERMEDIATES">
    ////////////////////////////////////////////// CHEMICAL INTERMEDIATES //////////////////////////////////////////////
    Item DE_IONIZED_WATER = register("de_ionized_water");
    Item VINEGAR = register("vinegar");
    Item SODIUM_HYDROXIDE = register("sodium_hydroxide");
    Item AMMONIA = register("ammonia");
    Item DIETHYLAMINE = register("diethylamine");
    Item ERGOTAMINE = register("ergotamine");
    Item STRAINER = register("strainer");
    Item ROOT_BARK = register("root_bark");
    Item BARK_SOLUTION_1 = register("bark_solution_1");
    Item BARK_SOLUTION_2 = register("bark_solution_2");
    Item BARK_SOLUTION_3 = register("bark_solution_3");
    Item BARK_SOLUTION_4 = register("bark_solution_4");
    Item BARK_SOLUTION_5 = register("bark_solution_5");
    Item MESCALINE = register("mescaline", new EdibleItem(
            new Item.Properties().setId(itemKey("mescaline")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item MESCALINE_TEA = register("mescaline_tea", new EdibleItem(
            new Item.Properties().setId(itemKey("mescaline_tea")).food(
                    new FoodProperties.Builder().alwaysEdible().nutrition(0).saturationModifier(0).build()
            ).craftRemainder(Items.GLASS_BOTTLE),
            ItemUseAnimation.DRINK
    ));
    Item NIC = register("nic", new EdibleItem(new Item.Properties().setId(itemKey("nic")).food(EdibleItem.NON_FILLING_EDIBLE, Consumables.DEFAULT_DRINK)));
    //</editor-fold>

    //<editor-fold desc="SYNTHETIC CHAINS">
    ////////////////////////////////////////////// SYNTHETIC CHAINS //////////////////////////////////////////////
    // FS 5.2 and 6: the owner-approved synthetic chains. Each dose item uses the class of its FS 4.2 route.

    ////////////////////////// SHARED MATERIALS /////////////////////////////
    Item PSYCH_DUST = register("psych_dust");
    Item SUNSHINE_SPIRIT = register("sunshine_spirit");
    /** A closing reality rift drops it ({@code RealityRiftEntity}, config {@code riftSaltDropChance}). */
    Item RIFT_SALT = register("rift_salt");

    ////////////////////////// METH /////////////////////////////
    Item GLASSMELT_BASE = register("glassmelt_base");
    Item SHARD_SLURRY = register("shard_slurry");
    Item CRYSTAL_METH = register("crystal_meth", new CocainePowderItem(
            new Item.Properties().setId(itemKey("crystal_meth")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// FENTANYL /////////////////////////////
    Item VOID_PASTE = register("void_paste");
    Item FENTANYL_POWDER = register("fentanyl_powder", new CocainePowderItem(
            new Item.Properties().setId(itemKey("fentanyl_powder")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// PCP /////////////////////////////
    Item ANGEL_WASH = register("angel_wash");
    SmokeableItem WET_JOINT = register("wet_joint", new SmokeableItem(
            new Item.Properties().setId(itemKey("wet_joint")).durability(2), 2, new Vector3f(0.75F, 0.8F, 0.7F)
    ));
    Item ANGEL_DUST = register("angel_dust", new CocainePowderItem(
            new Item.Properties().setId(itemKey("angel_dust")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));

    ////////////////////////// 25B-NBOMe /////////////////////////////
    Item BITTER_INK = register("bitter_ink");
    /** FS 5.2: the tab tooltip is {@code Bitter. Numbs the tongue.} */
    Item NBOME_BLOTTER = register("nbome_blotter", new DescribedEdibleItem(
            new Item.Properties().setId(itemKey("nbome_blotter")).food(EdibleItem.NON_FILLING_EDIBLE), "tooltip.orangesunshine.nbome_blotter"
    ));
    Item NBOME_BLOTTER_SHEET = registerBlotterSheet("nbome_blotter_sheet", () -> PSItems.NBOME_BLOTTER);

    ////////////////////////// FLAKKA /////////////////////////////
    Item FIZZ_GRIT = register("fizz_grit");
    /** FS 4.2: smoked with the eat action. */
    Item FLAKKA_GRAVEL = register("flakka_gravel", new SmokeableItem(
            new Item.Properties().setId(itemKey("flakka_gravel")), 1, new Vector3f(0.85F, 0.85F, 0.8F)
    ));

    ////////////////////////// HEROIN /////////////////////////////
    Item SHADE_OIL = register("shade_oil");
    /** FS 4.2: smoked in a smoking pipe or bong from the off hand (the substance file's {@code via} sources). */
    Item BLACK_TAR = register("black_tar");

    ////////////////////////// 2C-B /////////////////////////////
    Item ROSE_DUST = register("rose_dust");

    ////////////////////////// PILLS /////////////////////////////
    /** FS 5.2: presses counterfeit and genuine PERC-30 in the compound compressor. */
    Item PILL_BINDER = register("pill_binder");
    /** FS 5.2 prescription drugs: not crafted. Pharmacy chest loot ({@code chests/pharmacy}) and Dr. Fleur trades (FS 10.1). */
    Item OXYCODONE = register("oxycodone", new EdibleItem(
            new Item.Properties().setId(itemKey("oxycodone")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item VALIUM = register("valium", new EdibleItem(
            new Item.Properties().setId(itemKey("valium")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item XANAX = register("xanax", new EdibleItem(
            new Item.Properties().setId(itemKey("xanax")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    Item STEROIDS = register("steroids", new EdibleItem(
            new Item.Properties().setId(itemKey("steroids")).food(EdibleItem.NON_FILLING_EDIBLE)
    ));
    //</editor-fold>

    //<editor-fold desc="PSYCH MATERIALS">
    ////////////////////////////////////////////// PSYCH MATERIALS //////////////////////////////////////////////
    Item PSYCH_INGOT = register("psych_ingot");
    //</editor-fold>

    static ResourceKey<Item> itemKey(String name) {
        return ResourceKey.create(Registries.ITEM, OrangeSunshine.id(name));
    }

    static Item register(String name, Block block) {
        return register(name, new BlockItem(block, new Item.Properties().setId(itemKey(name))));
    }

    static Item register(String name) {
        return register(name, new Item(new Item.Properties().setId(itemKey(name))));
    }

    static <T extends Item> T register(String name, T item) {
        return Registry.register(BuiltInRegistries.ITEM, OrangeSunshine.id(name), item);
    }

    /** A full printed sheet ({@link BlotterSheetItem#fullSheet}) that tears into {@code tab}. */
    static Item registerBlotterSheet(String name, Supplier<Item> tab) {
        return register(name, new BlotterSheetItem(BlotterSheetItem.fullSheet(new Item.Properties().setId(itemKey(name))), tab));
    }

    static CompoundItem registerCompound(CompoundItem item){
        return register(item.getChemicalName(), item);
    }

    static MixtureItem registerMixture(MixtureItem item){
        return register(item.getChemicalName(), item);
    }

    /**
     * Gives the juniper boats the vanilla boat dispense behavior (Task 13b minor M-1): a
     * dispenser places the boat on the water in front of it instead of dropping the item.
     */
    static void bootstrap() {
        DispenserBlock.registerBehavior(JUNIPER_BOAT, new BoatDispenseItemBehavior(PSEntities.JUNIPER_BOAT));
        DispenserBlock.registerBehavior(JUNIPER_CHEST_BOAT, new BoatDispenseItemBehavior(PSEntities.JUNIPER_CHEST_BOAT));
    }
}
