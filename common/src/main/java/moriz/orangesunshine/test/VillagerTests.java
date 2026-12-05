package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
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

    /** {@code maxUses} and villager XP of every L16 trade (FS 10.1). */
    private static final int L16_MAX_USES = 10;
    private static final int L16_XP = 20;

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
        helper.succeed();
    }

    /** The dealer's level 2 list gains a bowl of kava for 2 emeralds (FS 10.1). */
    static void dealerSellsKavaBowl(GameTestHelper helper) {
        MerchantOffer offer = find(helper, villager(helper), PSTradeOffers.DRUG_DEALER_PROFESSION, sell(2, PSItems.FILLED_BOWL, 2));
        helper.assertValueEqual(PSFluids.KAVA, PSItems.FILLED_BOWL.getFluid(offer.getResult()), "fluid of the dealer's bowl");
        helper.succeed();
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
