package moriz.orangesunshine.entity;

import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.config.PSConfig;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.item.HowToBooks;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.platform.GameplayRegistryHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public interface PSTradeOffers {
    ResourceKey<PoiType> DRUG_DEALER_POI = poi("drug_dealer");
    ResourceKey<VillagerProfession> DRUG_DEALER_PROFESSION = profession("drug_dealer");
    VillagerProfession DRUG_DEALER = register(DRUG_DEALER_PROFESSION,
            type -> type.is(DRUG_DEALER_POI),
            type -> type.is(DRUG_DEALER_POI),
            ImmutableSet.of(
                    PSItems.WEED_SEEDS, PSItems.HOP_SEEDS, PSItems.TOBACCO_SEEDS,
                    PSItems.COCA_SEEDS, PSItems.COFFEA_CHERRIES, PSItems.MORNING_GLORY_SEEDS,
                    PSItems.WEED_BUD, PSItems.WEED_LEAF,
                    PSItems.TOBACCO_LEAVES, PSItems.COCA_LEAF,
                    PSItems.PEYOTE, PSItems.COFFEA_CHERRIES,
                    Items.BONE_MEAL
            ),
            ImmutableSet.of(Blocks.FARMLAND),
            SoundEvents.WANDERING_TRADER_DRINK_POTION
    );

    /**
     * FS 10: the L16 weed trader. Its job site is the drying table (judgment call 4), where it
     * works ({@link DryingTableWorkTask}, ruling P3-R51). It picks up the drying table inputs that
     * the dealer collected for that work before.
     */
    ResourceKey<PoiType> SHMOKESTACKZ_POI = poi("shmokestackz");
    ResourceKey<VillagerProfession> SHMOKESTACKZ_PROFESSION = profession("shmokestackz");
    VillagerProfession SHMOKESTACKZ = register(SHMOKESTACKZ_PROFESSION,
            type -> type.is(SHMOKESTACKZ_POI),
            type -> type.is(SHMOKESTACKZ_POI),
            ImmutableSet.of(PSItems.WEED_BUD, PSItems.WEED_LEAF, PSItems.TOBACCO_LEAVES, PSItems.COCA_LEAF, PSItems.PEYOTE),
            ImmutableSet.of(),
            SoundEvents.VILLAGER_WORK_CLERIC
    );

    /** FS 10: the L16 doctor with the sunflower head (client model {@code DrFleurModel}). Job site: the compound extractor. */
    ResourceKey<PoiType> DR_FLEUR_POI = poi("dr_fleur");
    ResourceKey<VillagerProfession> DR_FLEUR_PROFESSION = profession("dr_fleur");
    VillagerProfession DR_FLEUR = register(DR_FLEUR_PROFESSION,
            type -> type.is(DR_FLEUR_POI),
            type -> type.is(DR_FLEUR_POI),
            ImmutableSet.of(),
            ImmutableSet.of(),
            SoundEvents.VILLAGER_WORK_CLERIC
    );

    ResourceKey<VillagerProfession> DRUG_ADDICT_PROFESSION = profession("drug_addict");
    VillagerProfession DRUG_ADDICT = register(DRUG_ADDICT_PROFESSION,
            PoiType.NONE,
            VillagerProfession.ALL_ACQUIRABLE_JOBS,
            ImmutableSet.of(),
            ImmutableSet.of(),
            null
    );

    /** L16 {@code maxUses} and villager XP of every ShmokeStackz and Dr. Fleur trade (FS 10.1). */
    int L16_MAX_USES = 10;
    int L16_XP = 20;
    /** L16 price multiplier of those trades. */
    float L16_PRICE_MULTIPLIER = 0.05F;

    /**
     * Registers the job sites. A block state belongs to one POI type only, so each profession has
     * its own block (judgment call 4): the dealer the mixing table, ShmokeStackz the drying table
     * (which absorbs the iron drying table, an alias) and Dr. Fleur the compound extractor.
     */
    static void bootstrap() {
        registerPoi(DRUG_DEALER_POI, allStates(PSBlocks.MIXING_TABLE), 1, 1);
        registerPoi(SHMOKESTACKZ_POI, allStates(PSBlocks.DRYING_TABLE), 1, 1);
        registerPoi(DR_FLEUR_POI, allStates(PSBlocks.COMPOUND_EXTRACTOR), 1, 1);
    }

    private static Set<BlockState> allStates(Block block) {
        return Set.copyOf(block.getStateDefinition().getPossibleStates());
    }

    /**
     * Adds the trades of FS 10.1: the drug dealer, the drug addict, ShmokeStackz, Dr. Fleur, and the
     * farmer's extra trades if the config enables them. Called by {@code PSGameplay.bootstrap()}.
     */
    static void registerTrades(GameplayRegistryHelper gameplay) {
        PSConfig.Balancing balancing = OrangeSunshine.getConfig().balancing;
        gameplay.addVillagerTrades(DRUG_DEALER_PROFESSION, 1, List.of(
                sell(1, PSItems.WEED_LEAF, 1, 9, 1, 0.7f),
                sell(1, PSItems.WEED_SEEDS, 5, 12, 2, 0.5f),
                sell(1, PSItems.HASH_MUFFIN, 2, 3, 1, 0.7f),
                sell(1, PSItems.COCA_LEAF, 4, 4, 1, 0.5f),
                sell(2, PSItems.COCA_SEEDS, 4, 4, 1, 0.5f),
                sell(1, PSItems.PEYOTE, 5, 4, 4, 0.5f),
                sell(1, PSItems.CIGARETTE, 4, 2, 3, 0.8f)));
        gameplay.addVillagerTrades(DRUG_DEALER_PROFESSION, 2, List.of(
                sell(2, PSItems.DRIED_WEED_BUD, 2, 8, 2, 0.9f),
                sell(2, PSItems.DRIED_WEED_LEAF, 2, 5, 3, 0.8f),
                sell(3, PSItems.DRIED_PEYOTE, 10, 2, 2, 0.5f),
                sell(3, PSItems.DRIED_COCA_LEAVES, 20, 3, 2, 0.5f),
                sell(1, PSItems.CIGAR, 5, 2, 3, 0.5f),
                sell(1, PSItems.SMOKING_PIPE, 5, 2, 3, 0.5f),
                sell(6, PSItems.DRYING_TABLE, 1, 2, 3, 0.5f),
                sellStack(2, () -> PSItems.FILLED_BOWL.getDefaultStack(PSFluids.KAVA), 4, 3, 0.5f)));
        List<VillagerTrades.ItemListing> dealerLevel3 = new ArrayList<>(List.of(
                sell(5, PSItems.BROWN_SHROOMS, 8, 3, 3, 0.5f),
                sell(2, PSItems.RED_SHROOMS, 8, 3, 3, 0.5f),
                sell(3, PSItems.SYRINGE, 4, 3, 1, 0.5f),
                sell(3, PSItems.BONG, 4, 3, 1, 0.5f),
                sell(1, PSItems.PEYOTE_JOINT, 3, 2, 3, 0.5f),
                sell(1, PSItems.WEED_JOINT, 2, 2, 3, 0.5f)));
        if (balancing.enableHarmonium) {
            dealerLevel3.add(dyedForEmeralds(PSItems.HARMONIUM, 3, 7, 2));
        }
        gameplay.addVillagerTrades(DRUG_DEALER_PROFESSION, 3, dealerLevel3);
        // Judgment call 19: the dealer's PERC-30 is counterfeit, its contents are rolled at the first use.
        List<VillagerTrades.ItemListing> dealerLevel4 = new ArrayList<>(List.of(
                sellStack(2, PSTradeOffers::counterfeitPerc30, 4, 15, 0.2f)));
        dealerLevel4.addAll(howToBooks(4));
        gameplay.addVillagerTrades(DRUG_DEALER_PROFESSION, 4, dealerLevel4);
        gameplay.addVillagerTrades(DRUG_DEALER_PROFESSION, 5, howToBooks(5));
        gameplay.addVillagerTrades(DRUG_ADDICT_PROFESSION, 1, List.of(
                buy(5, PSItems.BROWN_SHROOMS, 8, 3, 3, 0.5f),
                buy(2, PSItems.RED_SHROOMS, 8, 3, 3, 0.5f),
                buy(1, PSItems.WEED_JOINT, 2, 2, 3, 0.5f),
                buy(1, PSItems.CIGARETTE, 4, 2, 3, 0.8f),
                buy(1, PSItems.CIGAR, 5, 2, 3, 0.5f),
                buy(1, PSItems.HASH_MUFFIN, 2, 3, 1, 0.7f),
                buy(4, PSItems.DRIED_WEED_BUD, 2, 8, 2, 0.9f),
                buy(4, PSItems.DRIED_WEED_LEAF, 2, 5, 3, 0.8f),
                buy(5, PSItems.DRIED_PEYOTE, 10, 2, 2, 0.5f),
                buy(5, PSItems.DRIED_COCA_LEAVES, 20, 3, 2, 0.5f)));
        registerShmokeStackzTrades(gameplay);
        registerDrFleurTrades(gameplay);
        if (balancing.worldGeneration.farmerDrugDeals) {
            gameplay.addVillagerTrades(VillagerProfession.FARMER, 1, List.of(
                    sell(2, PSItems.WINE_GRAPES, 3, 8, 1, 0.5F),
                    sell(1, PSItems.HOP_CONES, 1, 4, 1, 0.6F),
                    sell(1, PSItems.HOP_SEEDS, 1, 4, 1, 0.4F),
                    sell(1, PSItems.WOODEN_MUG, 1, 4, 1, 0.5F),
                    sell(4, PSItems.DRIED_TOBACCO, 1, 4, 1, 0.3F),
                    sell(2, PSItems.CIGARETTE, 1, 4, 1, 0.8F),
                    sell(2, PSItems.CIGAR, 1, 4, 1, 0.8F),
                    sell(2, PSItems.TOBACCO_SEEDS, 1, 4, 1, 0.3F),
                    sell(1, PSItems.COFFEE_BEANS, 1, 4, 1, 0.8F),
                    sell(1, PSItems.COFFEA_CHERRIES, 1, 4, 1, 0.6F)));
        }
    }

    /** FS 10.1, ShmokeStackz: the L16 weed trades, one item for one emerald. */
    private static void registerShmokeStackzTrades(GameplayRegistryHelper gameplay) {
        gameplay.addVillagerTrades(SHMOKESTACKZ_PROFESSION, 1, List.of(
                l16Buy(PSItems.WEED_BUD), l16Buy(PSItems.WEED_LEAF)));
        gameplay.addVillagerTrades(SHMOKESTACKZ_PROFESSION, 2, List.of(
                l16Buy(PSItems.DRIED_WEED_BUD), l16Buy(PSItems.DRIED_WEED_LEAF), l16Buy(PSItems.WEED_SEEDS)));
        gameplay.addVillagerTrades(SHMOKESTACKZ_PROFESSION, 3, List.of(
                l16Sell(1, PSItems.WEED_SEEDS), l16Sell(1, PSItems.WEED_JOINT)));
        gameplay.addVillagerTrades(SHMOKESTACKZ_PROFESSION, 4, List.of(
                l16Sell(1, PSItems.DRIED_WEED_BUD), l16Sell(1, PSItems.WEED_EXTRACT)));
        gameplay.addVillagerTrades(SHMOKESTACKZ_PROFESSION, 5, List.of(
                l16Sell(1, PSItems.WEED_EXTRACT), l16Sell(1, PSItems.WEED_JOINT)));
    }

    /**
     * FS 10.1, Dr. Fleur: the L16 trades (one item for one emerald) and the genuine prescriptions.
     * A PERC-30 without {@code PILL_CONTENTS} is genuine (judgment call 19).
     */
    private static void registerDrFleurTrades(GameplayRegistryHelper gameplay) {
        gameplay.addVillagerTrades(DR_FLEUR_PROFESSION, 1, List.of(
                l16Buy(PSItems.RED_SHROOMS), l16Buy(PSItems.BROWN_SHROOMS), l16Buy(PSItems.OPIUM_BOTTLE_0)));
        gameplay.addVillagerTrades(DR_FLEUR_PROFESSION, 2, List.of(
                l16Buy(PSItems.DRIED_RED_SHROOMS), l16Buy(PSItems.DRIED_BROWN_SHROOMS), l16Sell(2, PSItems.VALIUM)));
        gameplay.addVillagerTrades(DR_FLEUR_PROFESSION, 3, List.of(
                l16Sell(1, PSItems.LSD_BLOTTER), l16Sell(1, PSItems.ORANGESUNSINE_BLOTTER),
                l16Sell(3, PSItems.XANAX), l16Sell(3, PSItems.OXYCODONE)));
        gameplay.addVillagerTrades(DR_FLEUR_PROFESSION, 4, List.of(
                l16Sell(1, PSItems.DMT), l16Sell(1, PSItems.DMT_5_MEO),
                l16Sell(4, PSItems.PERC_30), l16Sell(4, PSItems.STEROIDS)));
        gameplay.addVillagerTrades(DR_FLEUR_PROFESSION, 5, List.of(
                l16Sell(1, PSItems.LSD_BOTTLE), l16Sell(1, PSItems.ORANGESUNSHINE_BOTTLE)));
    }

    /** FS 10.1: emerald price of a how-to book at dealer level 4 and 5. */
    int BOOK_PRICE_LEVEL_4 = 3;
    int BOOK_PRICE_LEVEL_5 = 5;

    /**
     * FS 10.1: the dealer sells the how-to books of {@code level} for emeralds plus a book, as a
     * librarian sells enchanted books.
     */
    private static List<VillagerTrades.ItemListing> howToBooks(int level) {
        int price = level == 4 ? BOOK_PRICE_LEVEL_4 : BOOK_PRICE_LEVEL_5;
        int experience = level == 4 ? 15 : 30;
        return HowToBooks.BOOKS.stream().filter(book -> book.dealerLevel() == level)
                .map(book -> (VillagerTrades.ItemListing) (world, entity, random) -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, price),
                        Optional.of(new ItemCost(Items.BOOK)),
                        HowToBooks.create(book.key()),
                        4,
                        experience,
                        0.2F))
                .toList();
    }

    private static ItemStack counterfeitPerc30() {
        ItemStack stack = new ItemStack(PSItems.PERC_30);
        stack.set(PSDataComponents.PILL_CONTENTS, PSDataComponents.PillContents.UNKNOWN);
        return stack;
    }

    /** The villager buys one {@code item} for one emerald, with the L16 uses, XP and price multiplier. */
    private static VillagerTrades.ItemListing l16Buy(Item item) {
        return buy(1, item, 1, L16_MAX_USES, L16_XP, L16_PRICE_MULTIPLIER);
    }

    /** The villager sells one {@code item} for {@code cost} emeralds, with the L16 uses, XP and price multiplier. */
    private static VillagerTrades.ItemListing l16Sell(int cost, Item item) {
        return sell(cost, item, 1, L16_MAX_USES, L16_XP, L16_PRICE_MULTIPLIER);
    }

    /** Sells a fresh copy of {@code result} (an item with components) for {@code cost} emeralds. */
    private static VillagerTrades.ItemListing sellStack(int cost, Supplier<ItemStack> result, int maxUses, int experience, float priceChange) {
        return (level, entity, random) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, cost),
                result.get(),
                maxUses,
                experience,
                priceChange
        );
    }

    /**
     * Sells {@code item} for emeralds, dyed in 1 to 3 random colors if it is dyeable. A copy of
     * vanilla {@code VillagerTrades.DyedArmorForEmeralds}, which is package-private on both loaders.
     */
    private static VillagerTrades.ItemListing dyedForEmeralds(Item item, int value, int maxUses, int experience) {
        return (level, entity, random) -> {
            ItemStack stack = new ItemStack(item);
            if (stack.is(ItemTags.DYEABLE)) {
                List<DyeItem> dyes = new ArrayList<>();
                dyes.add(randomDye(random));
                if (random.nextFloat() > 0.7F) {
                    dyes.add(randomDye(random));
                }
                if (random.nextFloat() > 0.8F) {
                    dyes.add(randomDye(random));
                }
                stack = DyedItemColor.applyDyes(stack, dyes);
            }
            return new MerchantOffer(new ItemCost(Items.EMERALD, value), stack, maxUses, experience, 0.2F);
        };
    }

    private static DyeItem randomDye(RandomSource random) {
        return DyeItem.byColor(DyeColor.byId(random.nextInt(16)));
    }

    private static VillagerTrades.ItemListing buy(int cost, Item returnItem, int returnCount, int maxUses, int experience, float priceChange) {
        return (level, entity, random) -> new MerchantOffer(
                new ItemCost(returnItem, returnCount),
                new ItemStack(Items.EMERALD, cost),
                maxUses,
                experience,
                priceChange
        );
    }

    private static VillagerTrades.ItemListing sell(int cost, Item returnItem, int returnCount, int maxUses, int experience, float priceChange) {
        return (level, entity, random) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, cost),
                new ItemStack(returnItem, returnCount),
                maxUses,
                experience,
                priceChange
        );
    }

    private static VillagerTrades.ItemListing trade(int cost, Item item, int count, Item returnItem, int returnCount, int maxUses, int experience, float priceChange) {
        return (level, entity, random) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, cost),
                Optional.of(new ItemCost(item, count)),
                new ItemStack(returnItem, returnCount),
                maxUses,
                experience,
                priceChange
        );
    }

    private static ResourceKey<PoiType> poi(String id) {
        return ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, OrangeSunshine.id(id));
    }

    private static ResourceKey<VillagerProfession> profession(String id) {
        return ResourceKey.create(Registries.VILLAGER_PROFESSION, OrangeSunshine.id(id));
    }

    private static VillagerProfession register(ResourceKey<VillagerProfession> key, Predicate<Holder<PoiType>> heldWorkstation, Predicate<Holder<PoiType>> acquirableWorkstation, ImmutableSet<Item> gatherableItems, ImmutableSet<Block> secondaryJobSites, @Nullable SoundEvent workSound) {
        return Registry.register(
                BuiltInRegistries.VILLAGER_PROFESSION,
                key.identifier(),
                new VillagerProfession(
                        Component.translatable("entity.minecraft.villager." + key.identifier().getPath()),
                        heldWorkstation,
                        acquirableWorkstation,
                        gatherableItems,
                        secondaryJobSites,
                        workSound
                )
        );
    }

    /** Registers the POI type and maps its block states to it, through the loader API. */
    private static PoiType registerPoi(ResourceKey<PoiType> key, java.util.Set<BlockState> states, int maxTickets, int validRange) {
        return Services.platform().registerPoiType(key, states, maxTickets, validRange);
    }
}
