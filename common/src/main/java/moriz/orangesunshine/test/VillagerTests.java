package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.DryingTableBlockEntity;
import moriz.orangesunshine.entity.DryingTableWorkTask;
import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.mixin.GateBehaviorAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.UseBonemeal;
import net.minecraft.world.entity.ai.behavior.VillagerGoalPackages;
import net.minecraft.world.entity.ai.behavior.WorkAtPoi;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * GameTests for the villagers of FS 10: the job site of each profession, the trade tables of
 * FS 10.1 for ShmokeStackz and Dr. Fleur, the prescriptions and the dealer's new trades. The
 * tests read the trade table that the loader merged into {@link VillagerTrades#TRADES} (see
 * {@code PSGameTests.dealerTradesPresent}) and build every offer of a level, not the two that a
 * villager picks at random.
 */
final class VillagerTests {
    static final String SHMOKESTACKZ_POI = "shmokestackz_poi_is_drying_table";
    static final String DR_FLEUR_POI = "dr_fleur_poi_is_compound_extractor";
    static final String SHMOKESTACKZ_ALIAS = "shmoke_stackz_profession_alias_resolves";
    static final String TRADE_TABLES = "shmokestackz_and_dr_fleur_trades_match_feature_spec";
    static final String PRESCRIPTIONS = "dr_fleur_sells_prescriptions";
    static final String COUNTERFEIT = "dealer_sells_counterfeit_perc30";
    static final String KAVA = "dealer_sells_kava_bowl";
    static final String PROFESSION_TEXTURES = "every_mod_profession_has_villager_and_zombie_textures";
    static final String DRYING_WORK = "shmokestackz_works_the_drying_table";
    static final String WORK_PACKAGES = "drying_table_work_belongs_to_shmokestackz";
    static final String DEALER_RESTOCK = "dealer_restocks_at_mixing_table";
    static final String STALE_POI = "stale_mod_poi_records_repair_on_section_load";
    static final String CORRECT_POI = "correct_mod_poi_record_is_kept_on_section_load";

    /** {@code maxUses} and villager XP of every L16 trade (FS 10.1). */
    private static final int L16_MAX_USES = 10;
    private static final int L16_XP = 20;
    /** Price multiplier of every L16 trade ({@code origin/1.16.5} {@code ModVillagers.java}). */
    private static final float L16_PRICE_MULTIPLIER = 0.05F;

    /** Where the drying table of {@link #shmokestackzWorksTheDryingTable} stands, and its villager. */
    private static final BlockPos TABLE = new BlockPos(0, 1, 0);
    private static final BlockPos WORKER = new BlockPos(1, 1, 0);
    /** The output slot and the 9 input slots of the drying table. */
    private static final int OUTPUT_SLOT = 0;
    private static final int INPUT_SLOTS = 9;

    private VillagerTests() {
    }

    /** One FS 10.1 entry: the villager sells ({@code sell}) or buys one {@code item} for {@code emeralds}. */
    private record Row(int level, boolean sell, Item item, int emeralds) {
        String describe() {
            return "level " + level + " " + (sell ? "sell " : "buy ") + BuiltInRegistries.ITEM.getKey(item).getPath() + " for " + emeralds;
        }
    }

    private static Row sell(int level, Item item, int emeralds) {
        return new Row(level, true, item, emeralds);
    }

    private static Row buy(int level, Item item, int emeralds) {
        return new Row(level, false, item, emeralds);
    }

    /** FS 10.1, ShmokeStackz: L16 entries, 1 item for 1 emerald. */
    private static final List<Row> SHMOKESTACKZ_TRADES = List.of(
            buy(1, PSItems.WEED_BUD, 1), buy(1, PSItems.WEED_LEAF, 1),
            buy(2, PSItems.DRIED_WEED_BUD, 1), buy(2, PSItems.DRIED_WEED_LEAF, 1), buy(2, PSItems.WEED_SEEDS, 1),
            sell(3, PSItems.WEED_SEEDS, 1), sell(3, PSItems.WEED_JOINT, 1),
            sell(4, PSItems.DRIED_WEED_BUD, 1), sell(4, PSItems.WEED_EXTRACT, 1),
            sell(5, PSItems.WEED_EXTRACT, 1), sell(5, PSItems.WEED_JOINT, 1));

    /** FS 10.1, Dr. Fleur: L16 entries (1 emerald) and the new prescriptions. */
    private static final List<Row> DR_FLEUR_TRADES = List.of(
            buy(1, PSItems.RED_SHROOMS, 1), buy(1, PSItems.BROWN_SHROOMS, 1), buy(1, PSItems.OPIUM_BOTTLE_0, 1),
            buy(2, PSItems.DRIED_RED_SHROOMS, 1), buy(2, PSItems.DRIED_BROWN_SHROOMS, 1), sell(2, PSItems.VALIUM, 2),
            sell(3, PSItems.LSD_BLOTTER, 1), sell(3, PSItems.ORANGESUNSINE_BLOTTER, 1),
            sell(3, PSItems.XANAX, 3), sell(3, PSItems.OXYCODONE, 3),
            sell(4, PSItems.DMT, 1), sell(4, PSItems.DMT_5_MEO, 1), sell(4, PSItems.PERC_30, 4), sell(4, PSItems.STEROIDS, 4),
            sell(5, PSItems.LSD_BOTTLE, 1), sell(5, PSItems.ORANGESUNSHINE_BOTTLE, 1));

    /** The prescriptions Dr. Fleur sells (FS 10.1, new): genuine, from level 2 to 4. */
    private static final List<Row> PRESCRIPTION_TRADES = List.of(
            sell(2, PSItems.VALIUM, 2), sell(3, PSItems.XANAX, 3), sell(3, PSItems.OXYCODONE, 3),
            sell(4, PSItems.PERC_30, 4), sell(4, PSItems.STEROIDS, 4));

    /** The drying table is ShmokeStackz's job site again (judgment call 4). */
    static void shmokestackzPoiIsDryingTable(GameTestHelper helper) {
        assertPoi(helper, PSBlocks.DRYING_TABLE, PSTradeOffers.SHMOKESTACKZ_POI);
        helper.succeed();
    }

    static void drFleurPoiIsCompoundExtractor(GameTestHelper helper) {
        assertPoi(helper, PSBlocks.COMPOUND_EXTRACTOR, PSTradeOffers.DR_FLEUR_POI);
        helper.succeed();
    }

    /** Every state of {@code block} maps to {@code poi} (the loader POI API maps the states). */
    static void assertPoi(GameTestHelper helper, Block block, ResourceKey<PoiType> poi) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            Optional<Holder<PoiType>> found = PoiTypes.forState(state);
            helper.assertTrue(found.isPresent() && found.get().is(poi),
                    state + " maps to " + poi.identifier() + ", got " + found.map(Holder::getRegisteredName).orElse("none"));
        }
    }

    /** The L12 profession id {@code shmoke_stackz} loads as {@code shmokestackz} (FS 14, judgment call 5). */
    static void shmokeStackzProfessionAliasResolves(GameTestHelper helper) {
        helper.assertValueEqual(BuiltInRegistries.VILLAGER_PROFESSION.getValue(PSTradeOffers.SHMOKESTACKZ_PROFESSION),
                BuiltInRegistries.VILLAGER_PROFESSION.getValue(OrangeSunshine.id("shmoke_stackz")), "profession of shmoke_stackz");
        helper.succeed();
    }

    /**
     * The ShmokeStackz and Dr. Fleur tables hold exactly the FS 10.1 rows, and each offer has the
     * L16 {@code maxUses} and villager XP.
     */
    static void shmokestackzAndDrFleurTradesMatchFeatureSpec(GameTestHelper helper) {
        Villager villager = villager(helper);
        assertTable(helper, villager, PSTradeOffers.SHMOKESTACKZ_PROFESSION, SHMOKESTACKZ_TRADES);
        assertTable(helper, villager, PSTradeOffers.DR_FLEUR_PROFESSION, DR_FLEUR_TRADES);
        helper.succeed();
    }

    /** Dr. Fleur sells genuine prescriptions: none of them carries pill contents (judgment call 19). */
    static void drFleurSellsPrescriptions(GameTestHelper helper) {
        Villager villager = villager(helper);
        for (Row row : PRESCRIPTION_TRADES) {
            MerchantOffer offer = find(helper, villager, PSTradeOffers.DR_FLEUR_PROFESSION, row);
            helper.assertFalse(offer.getResult().has(PSDataComponents.PILL_CONTENTS),
                    "Dr. Fleur's " + row.describe() + " is genuine, got " + offer.getResult().get(PSDataComponents.PILL_CONTENTS));
        }
        helper.succeed();
    }

    /** The dealer's level 4 PERC-30 is counterfeit: its contents are unknown until the first use (judgment call 19). */
    static void dealerSellsCounterfeitPerc30(GameTestHelper helper) {
        MerchantOffer offer = find(helper, villager(helper), PSTradeOffers.DRUG_DEALER_PROFESSION, sell(4, PSItems.PERC_30, 2));
        helper.assertValueEqual(PSDataComponents.PillContents.UNKNOWN, offer.getResult().get(PSDataComponents.PILL_CONTENTS),
                "pill contents of the dealer's PERC-30");
        assertOfferValues(helper, offer, 4, 15, 0.2F, "the dealer's PERC-30");
        helper.succeed();
    }

    /** The dealer's level 2 list gains a bowl of kava for 2 emeralds (FS 10.1). */
    static void dealerSellsKavaBowl(GameTestHelper helper) {
        MerchantOffer offer = find(helper, villager(helper), PSTradeOffers.DRUG_DEALER_PROFESSION, sell(2, PSItems.FILLED_BOWL, 2));
        helper.assertValueEqual(PSFluids.KAVA, PSItems.FILLED_BOWL.getFluid(offer.getResult()), "fluid of the dealer's bowl");
        assertOfferValues(helper, offer, 4, 3, 0.5F, "the dealer's kava bowl");
        helper.succeed();
    }

    /** {@code maxUses}, villager XP and price multiplier of one offer. */
    private static void assertOfferValues(GameTestHelper helper, MerchantOffer offer, int maxUses, int xp, float multiplier, String name) {
        helper.assertValueEqual(maxUses, offer.getMaxUses(), "maxUses of " + name);
        helper.assertValueEqual(xp, offer.getXp(), "villager XP of " + name);
        helper.assertValueEqual(multiplier, offer.getPriceMultiplier(), "price multiplier of " + name);
    }

    /**
     * Every profession of this mod has a villager and a zombie villager profession texture
     * (Task 14 review, ruling P3-R52). The vanilla profession layer binds both by the profession
     * id, also for Dr. Fleur, whose living model hides that layer.
     */
    static void everyModProfessionHasVillagerAndZombieTextures(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        List<String> checked = new ArrayList<>();
        for (var id : BuiltInRegistries.VILLAGER_PROFESSION.keySet()) {
            if (!RegistryCoverageTests.isOurs(id)) {
                continue;
            }
            checked.add(id.getPath());
            for (String entity : List.of("villager", "zombie_villager")) {
                String path = "assets/" + id.getNamespace() + "/textures/entity/" + entity + "/profession/" + id.getPath() + ".png";
                if (!RegistryCoverageTests.modResourceExists(path)) {
                    missing.add(path);
                }
            }
        }
        helper.assertTrue(checked.size() >= 4, "the mod registers its 4 professions, got " + checked);
        helper.assertTrue(missing.isEmpty(), "profession textures missing: " + missing);
        helper.succeed();
    }

    /**
     * A ShmokeStackz villager at its drying table (ruling P3-R51): it fills the 9 empty input
     * slots with one item each from its inventory, and later takes the dried output without
     * touching the next load. The test calls the work task's workstation step directly.
     */
    static void shmokestackzWorksTheDryingTable(GameTestHelper helper) {
        helper.setBlock(TABLE, PSBlocks.DRYING_TABLE);
        DryingTableBlockEntity table = helper.getBlockEntity(TABLE, DryingTableBlockEntity.class);
        Villager villager = helper.spawn(EntityType.VILLAGER, WORKER);
        villager.setVillagerData(villager.getVillagerData().withProfession(helper.getLevel().registryAccess(), PSTradeOffers.SHMOKESTACKZ_PROFESSION));
        villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(TABLE)));
        villager.getInventory().addItem(new ItemStack(PSItems.WEED_BUD, INPUT_SLOTS + 3));
        DryingTableWorkTask task = new DryingTableWorkTask();

        task.useWorkstation(helper.getLevel(), villager);
        helper.assertTrue(table.getStack(OUTPUT_SLOT).isEmpty(), "the output slot stays empty, got " + table.getStack(OUTPUT_SLOT));
        for (int slot = 1; slot <= INPUT_SLOTS; slot++) {
            ItemStack input = table.getStack(slot);
            helper.assertTrue(input.is(PSItems.WEED_BUD) && input.getCount() == 1, "input slot " + slot + " holds 1 weed bud, got " + input);
        }
        helper.assertValueEqual(3, villager.getInventory().countItem(PSItems.WEED_BUD), "weed buds left with ShmokeStackz");

        table.setStack(OUTPUT_SLOT, new ItemStack(PSItems.DRIED_WEED_BUD, 3));
        task.useWorkstation(helper.getLevel(), villager);
        helper.assertTrue(table.getStack(OUTPUT_SLOT).isEmpty(), "ShmokeStackz takes the output, got " + table.getStack(OUTPUT_SLOT));
        helper.assertValueEqual(3, villager.getInventory().countItem(PSItems.DRIED_WEED_BUD), "dried weed buds with ShmokeStackz");
        for (int slot = 1; slot <= INPUT_SLOTS; slot++) {
            helper.assertTrue(table.getStack(slot).is(PSItems.WEED_BUD), "the full table keeps input slot " + slot + ", got " + table.getStack(slot));
        }
        helper.assertValueEqual(3, villager.getInventory().countItem(PSItems.WEED_BUD), "weed buds left with ShmokeStackz after the full table");
        helper.succeed();
    }

    /**
     * The work package of ShmokeStackz holds the drying table work. The dealer's work package does
     * not, and keeps its own work (ruling P3-R51).
     */
    static void dryingTableWorkBelongsToShmokestackz(GameTestHelper helper) {
        List<BehaviorControl<?>> shmokestackz = workBehaviors(PSTradeOffers.SHMOKESTACKZ_PROFESSION);
        helper.assertTrue(shmokestackz.stream().anyMatch(DryingTableWorkTask.class::isInstance),
                "the ShmokeStackz work package holds DryingTableWorkTask, got " + names(shmokestackz));
        List<BehaviorControl<?>> dealer = workBehaviors(PSTradeOffers.DRUG_DEALER_PROFESSION);
        helper.assertFalse(dealer.stream().anyMatch(DryingTableWorkTask.class::isInstance),
                "the dealer work package holds no DryingTableWorkTask, got " + names(dealer));
        helper.assertTrue(dealer.stream().anyMatch(UseBonemeal.class::isInstance),
                "the dealer work package keeps UseBonemeal, got " + names(dealer));
        helper.assertTrue(dealer.stream().anyMatch(behavior -> behavior.getClass() == WorkAtPoi.class),
                "the dealer work package holds a plain vanilla WorkAtPoi (ruling P3-R51 corrected), got " + names(dealer));
        helper.succeed();
    }

    /**
     * Final review C-1, ruling P3-R51 corrected: a drug dealer whose offers are all used up restocks
     * when the plain WorkAtPoi of its work package starts at its mixing table. The villager has no AI,
     * so only the test starts the behaviour. WorkAtPoi starts on a coin flip, and at most every 300
     * game ticks, so the test retries each tick.
     */
    static void dealerRestocksAtMixingTable(GameTestHelper helper) {
        helper.setBlock(TABLE, PSBlocks.MIXING_TABLE);
        Villager villager = helper.spawn(EntityType.VILLAGER, WORKER);
        villager.setNoAi(true);
        villager.setVillagerData(villager.getVillagerData().withProfession(helper.getLevel().registryAccess(), PSTradeOffers.DRUG_DEALER_PROFESSION));
        villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(TABLE)));
        helper.assertFalse(villager.getOffers().isEmpty(), "the dealer has offers");
        villager.getOffers().forEach(MerchantOffer::setToOutOfStock);
        @SuppressWarnings("unchecked")
        Optional<BehaviorControl<Villager>> work = workBehaviors(PSTradeOffers.DRUG_DEALER_PROFESSION).stream()
                .filter(behavior -> behavior.getClass() == WorkAtPoi.class)
                .map(behavior -> (BehaviorControl<Villager>) behavior)
                .findFirst();
        helper.succeedWhen(() -> {
            helper.assertTrue(work.isPresent(), "the dealer work package holds a WorkAtPoi");
            for (int i = 0; i < 16; i++) {
                work.get().tryStart(helper.getLevel(), villager, helper.getLevel().getGameTime());
            }
            for (MerchantOffer offer : villager.getOffers()) {
                helper.assertValueEqual(0, offer.getUses(), "uses of the dealer offer " + offer.getResult() + " after work at the mixing table");
            }
        });
    }

    /**
     * Final review C, Task 14 M-3: a world saved before Plan 3 keeps a drying table under the
     * {@code drug_dealer} POI and gives a mixing table no record. Vanilla rebuilds only invalid POI
     * sections, so the mod repairs mod POI records when a section loads
     * ({@code PoiManager.checkConsistencyWithBlocks}). The test writes both stale states into a
     * loaded section and runs that check.
     */
    static void staleModPoiRecordsRepairOnSectionLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PoiManager pois = level.getPoiManager();
        BlockPos dryingTable = helper.absolutePos(TABLE);
        BlockPos mixingTable = helper.absolutePos(WORKER);
        helper.setBlock(TABLE, PSBlocks.DRYING_TABLE);
        helper.setBlock(WORKER, PSBlocks.MIXING_TABLE);
        pois.remove(dryingTable);
        pois.add(dryingTable, BuiltInRegistries.POINT_OF_INTEREST_TYPE.getOrThrow(PSTradeOffers.DRUG_DEALER_POI));
        pois.remove(mixingTable);
        helper.assertTrue(pois.getType(dryingTable).filter(type -> type.is(PSTradeOffers.DRUG_DEALER_POI)).isPresent(), "the drying table starts under drug_dealer");
        helper.assertTrue(pois.getType(mixingTable).isEmpty(), "the mixing table starts without a record");
        for (BlockPos pos : List.of(dryingTable, mixingTable)) {
            pois.checkConsistencyWithBlocks(SectionPos.of(pos), level.getChunkAt(pos).getSection(level.getSectionIndex(pos.getY())));
        }
        helper.assertTrue(pois.getType(dryingTable).filter(type -> type.is(PSTradeOffers.SHMOKESTACKZ_POI)).isPresent(),
                "the drying table record after the section check is shmokestackz, got " + pois.getType(dryingTable).map(Holder::getRegisteredName));
        helper.assertTrue(pois.getType(mixingTable).filter(type -> type.is(PSTradeOffers.DRUG_DEALER_POI)).isPresent(),
                "the mixing table record after the section check is drug_dealer, got " + pois.getType(mixingTable).map(Holder::getRegisteredName));
        helper.setBlock(TABLE, net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(WORKER, net.minecraft.world.level.block.Blocks.AIR);
        helper.succeed();
    }

    /**
     * Plan 3 final fix wave re-review: the POI repair leaves a correct mod record alone. The mixing
     * table keeps the same {@code drug_dealer} record, with the ticket a dealer took, after the
     * section check. A replaced record would be a new instance with a free ticket.
     */
    static void correctModPoiRecordIsKeptOnSectionLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PoiManager pois = level.getPoiManager();
        BlockPos mixingTable = helper.absolutePos(WORKER);
        helper.setBlock(WORKER, PSBlocks.MIXING_TABLE);
        try {
            pois.remove(mixingTable);
            pois.add(mixingTable, BuiltInRegistries.POINT_OF_INTEREST_TYPE.getOrThrow(PSTradeOffers.DRUG_DEALER_POI));
            java.util.function.Predicate<Holder<PoiType>> dealer = type -> type.is(PSTradeOffers.DRUG_DEALER_POI);
            helper.assertValueEqual(Optional.of(mixingTable), pois.take(dealer, (type, pos) -> pos.equals(mixingTable), mixingTable, 1),
                    "a dealer takes the mixing table ticket");
            PoiRecord before = pois.getInRange(dealer, mixingTable, 0, PoiManager.Occupancy.ANY).findFirst().orElseThrow();
            pois.checkConsistencyWithBlocks(SectionPos.of(mixingTable),
                    level.getChunkAt(mixingTable).getSection(level.getSectionIndex(mixingTable.getY())));
            Optional<PoiRecord> after = pois.getInRange(dealer, mixingTable, 0, PoiManager.Occupancy.ANY).findFirst();
            helper.assertTrue(after.isPresent() && after.get() == before, "the mixing table keeps its drug_dealer record after the section check");
            helper.assertValueEqual(0L, pois.getCountInRange(dealer, mixingTable, 0, PoiManager.Occupancy.HAS_SPACE),
                    "free drug_dealer tickets at the mixing table after the section check");
        } finally {
            // PoiManager.release throws without a record (a failure between remove and add), so release only a record.
            if (pois.getType(mixingTable).isPresent()) {
                pois.release(mixingTable);
            }
            helper.setBlock(WORKER, net.minecraft.world.level.block.Blocks.AIR);
        }
        helper.succeed();
    }

    /** Every behaviour of the work package of {@code profession}, also those inside a gate such as {@code RunOne}. */
    private static List<BehaviorControl<?>> workBehaviors(ResourceKey<VillagerProfession> profession) {
        List<BehaviorControl<?>> behaviors = new ArrayList<>();
        Holder<VillagerProfession> holder = BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(profession);
        VillagerGoalPackages.getWorkPackage(holder, 0.5F).forEach(pair -> collect(pair.getSecond(), behaviors));
        return behaviors;
    }

    private static void collect(BehaviorControl<?> behavior, List<BehaviorControl<?>> behaviors) {
        behaviors.add(behavior);
        if (behavior instanceof GateBehavior<?> gate) {
            ((GateBehaviorAccessor) gate).orangesunshine$getBehaviors().stream()
                    .forEach(inner -> collect((BehaviorControl<?>) inner, behaviors));
        }
    }

    private static List<String> names(List<BehaviorControl<?>> behaviors) {
        return behaviors.stream().map(behavior -> behavior.getClass().getSimpleName()).toList();
    }

    private static Villager villager(GameTestHelper helper) {
        return helper.spawn(EntityType.VILLAGER, new BlockPos(1, 2, 1));
    }

    /** Every offer of every listing of {@code profession} at {@code level}. */
    private static List<MerchantOffer> offers(GameTestHelper helper, Villager villager, ResourceKey<VillagerProfession> profession, int level) {
        var table = VillagerTrades.TRADES.get(profession);
        helper.assertTrue(table != null, profession.identifier() + " has a trade table");
        VillagerTrades.ItemListing[] listings = table.get(level);
        List<MerchantOffer> offers = new ArrayList<>();
        if (listings != null) {
            for (VillagerTrades.ItemListing listing : listings) {
                MerchantOffer offer = listing.getOffer(helper.getLevel(), villager, helper.getLevel().getRandom());
                helper.assertTrue(offer != null, profession.identifier() + " level " + level + " builds an offer");
                offers.add(offer);
            }
        }
        return offers;
    }

    /** The offer of {@code profession} that matches {@code row}, or a failure naming the offers there are. */
    private static MerchantOffer find(GameTestHelper helper, Villager villager, ResourceKey<VillagerProfession> profession, Row row) {
        List<MerchantOffer> offers = offers(helper, villager, profession, row.level());
        return offers.stream().filter(offer -> matches(offer, row)).findFirst()
                .orElseThrow(() -> helper.assertionException(profession.identifier() + " has no offer " + row.describe()
                        + ", got " + describe(offers)));
    }

    private static void assertTable(GameTestHelper helper, Villager villager, ResourceKey<VillagerProfession> profession, List<Row> rows) {
        for (int level = 1; level <= 5; level++) {
            int current = level;
            List<MerchantOffer> offers = offers(helper, villager, profession, level);
            TreeSet<String> expected = new TreeSet<>(rows.stream().filter(row -> row.level() == current).map(Row::describe).toList());
            TreeSet<String> actual = new TreeSet<>();
            for (MerchantOffer offer : offers) {
                actual.add(describe(offer, current));
                helper.assertValueEqual(L16_MAX_USES, offer.getMaxUses(), "maxUses of " + describe(offer, current));
                helper.assertValueEqual(L16_XP, offer.getXp(), "villager XP of " + describe(offer, current));
                helper.assertValueEqual(L16_PRICE_MULTIPLIER, offer.getPriceMultiplier(), "price multiplier of " + describe(offer, current));
            }
            helper.assertValueEqual(expected, actual, profession.identifier().getPath() + " level " + level + " trades");
        }
    }

    private static boolean matches(MerchantOffer offer, Row row) {
        return describe(offer, row.level()).equals(row.describe());
    }

    /** Describes an offer of one item for emeralds or emeralds for one item in the form of {@link Row#describe()}. */
    private static String describe(MerchantOffer offer, int level) {
        ItemStack result = offer.getResult();
        ItemStack cost = offer.getBaseCostA();
        if (!offer.getCostB().isEmpty()) {
            return "level " + level + " barter " + offer;
        }
        if (cost.is(Items.EMERALD) && result.getCount() == 1) {
            return new Row(level, true, result.getItem(), cost.getCount()).describe();
        }
        if (result.is(Items.EMERALD) && cost.getCount() == 1) {
            return new Row(level, false, cost.getItem(), result.getCount()).describe();
        }
        return "level " + level + " " + cost + " for " + result;
    }

    private static String describe(List<MerchantOffer> offers) {
        return offers.stream().map(offer -> offer.getBaseCostA() + " for " + offer.getResult()).toList().toString();
    }
}
