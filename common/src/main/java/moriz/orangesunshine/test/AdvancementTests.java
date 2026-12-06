package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.MashTubBlockEntity;
import moriz.orangesunshine.entity.PSTradeOffers;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.fluid.AlcoholicFluid;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.recipe.MashingRecipe;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * GameTests of the restored advancements (Task 13c, rulings P3-R39 and P3-R43). Each test grants
 * an advancement through the real path of its trigger with a joined mock player
 * ({@link RegistryCoverageTests.MockServerPlayer}), which has a {@code PlayerAdvancements}.
 */
final class AdvancementTests {
    static final String DOSE = "dose_grants_drug_effects_advancement";
    static final String WINE = "wine_grants_drink_wine";
    static final String MASH = "mash_deposit_grants_wash_advancement";
    static final String VILLAGER = "feeding_villager_grants_advancement";
    static final String HANGOVER = "hangover_grants_advancement";
    static final String DRINK_ICONS = "drink_icons_grant_their_advancement";
    static final String DRYING = "drying_advancements_need_dried_items";

    /** The dose-able substances of {@code all_drugs} (ruling P3-R43 Q2). */
    private static final List<String> ALL_DRUGS = List.of(
            "alcohol", "cannabis", "psilocybin", "nicotine", "cocaine",
            "caffeine", "bath_salts", "lsd", "kava", "mescaline");
    /** Maturations that the item shows as red grape wine: young, slightly aged, aged and well aged. */
    private static final int[] WINE_MATURATIONS = {1, 4, 8, 14};
    private static final String WHEAT_HOP_RECIPE = "fluids/mash_table_with_wheat_hop";
    private static final BlockPos TUB = new BlockPos(0, 1, 0);
    /** The advancements that {@code minecraft:consume_item} grants for a drink. */
    private static final List<String> DRINK_ADVANCEMENTS = List.of(
            "drink_wine", "drink_brandy", "drink_beer", "drink_mature_beer", "drink_rum", "drink_basi");
    /** The sleep deprivation that one hangover adds. */
    private static final double HANGOVER_SLEEP_DEPRIVATION = 0.25;

    private AdvancementTests() {
    }

    /** Dosing every substance of {@code all_drugs} through {@link DoseEngine} grants it with the last dose, not before. */
    static void doseGrantsDrugEffectsAdvancement(GameTestHelper helper) {
        AdvancementHolder allDrugs = advancement(helper, "all_drugs");
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            for (String substance : ALL_DRUGS) {
                helper.assertFalse(done(player, allDrugs), "all_drugs is granted before " + substance + " is dosed");
                dose(helper, player, substance, PotencyTier.COMMON);
            }
            helper.assertTrue(done(player, allDrugs), "all_drugs is granted once every substance of it is dosed");
        }
        helper.succeed();
    }

    /** Drinking red grape juice does not grant drink_wine. Drinking the grape wine of each maturation does. */
    static void wineGrantsDrinkWine(GameTestHelper helper) {
        AdvancementHolder drinkWine = advancement(helper, "drink_wine");
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            drink(helper, player, 0, 0);
            helper.assertFalse(done(player, drinkWine), "drinking red grape juice grants drink_wine");
            for (int maturation : WINE_MATURATIONS) {
                drink(helper, player, AlcoholicFluid.FERMENTATION_STEPS, maturation);
                helper.assertTrue(done(player, drinkWine), "drinking red grape wine of maturation " + maturation + " grants drink_wine");
                revoke(player, drinkWine);
            }
        }
        helper.succeed();
    }

    /**
     * A player deposits the wheat_hop recipe into a mash tub of water. The last deposit starts the
     * stew and grants wash_beer, and no other wash advancement.
     */
    static void mashDepositGrantsWashAdvancement(GameTestHelper helper) {
        MashingRecipe recipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, OrangeSunshine.id(WHEAT_HOP_RECIPE)))
                .map(holder -> holder.value() instanceof MashingRecipe mashing ? mashing : null)
                .orElseThrow(() -> helper.assertionException(WHEAT_HOP_RECIPE + " is not a loaded mashing recipe"));
        helper.assertTrue(recipe.getOutputFluid().fluid() == PSFluids.WHEAT_HOP, WHEAT_HOP_RECIPE + " makes wheat_hop");
        List<Item> deposits = List.of(Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, PSItems.HOP_CONES, PSItems.HOP_CONES);
        helper.assertTrue(deposits.size() == recipe.getIngredients().size(), WHEAT_HOP_RECIPE + " needs " + deposits.size() + " ingredients");

        AdvancementHolder washBeer = advancement(helper, "wash_beer");
        AdvancementHolder washGrapes = advancement(helper, "wash_grapes");
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(TUB, PSBlocks.MASH_TUB);
        MashTubBlockEntity tub = helper.getBlockEntity(TUB, MashTubBlockEntity.class);
        helper.assertTrue(tub.depositIngredient(MachineTests.filled(Items.BUCKET, recipe.getPoolFluid().fluid(),
                recipe.getPoolFluid().attributes())).getResult() == InteractionResult.SUCCESS, "the tub took no water");
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            for (Item item : deposits) {
                helper.assertFalse(done(player, washBeer), "wash_beer is granted before the stew starts, supplied " + tub.getSuppliedIngredients());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                helper.useBlock(TUB, player);
                helper.assertTrue(player.getMainHandItem().isEmpty(), "the tub did not take " + item + ", it holds "
                        + tub.getTank(Direction.UP).getFluidType().getId() + " and supplied " + tub.getSuppliedIngredients());
            }
            helper.assertTrue(done(player, washBeer), "the deposit that starts the wheat_hop stew grants wash_beer");
            helper.assertFalse(done(player, washGrapes), "the wheat_hop stew grants wash_grapes");
        } finally {
            RegistryCoverageTests.clearArea(helper);
        }
        helper.succeed();
    }

    /** Feeding a hash muffin to a jobless villager grants feed_a_villager. */
    static void feedingVillagerGrantsAdvancement(GameTestHelper helper) {
        AdvancementHolder feedVillager = advancement(helper, "feed_a_villager");
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(0, 2, 0));
        villager.setVillagerData(villager.getVillagerData().withProfession(helper.getLevel().registryAccess(), VillagerProfession.NONE));
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSItems.HASH_MUFFIN));
            villager.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(villager.getVillagerData().profession().is(PSTradeOffers.DRUG_ADDICT_PROFESSION),
                    "the fed villager is a drug addict, got " + villager.getVillagerData().profession().getRegisteredName());
            helper.assertTrue(done(player, feedVillager), "feeding a villager a hash muffin grants feed_a_villager");
        } finally {
            villager.discard();
        }
        helper.succeed();
    }

    /**
     * The hangover (ruling P3-R49, review findings 1 to 4 of fix round 1). A night's sleep while
     * sober gives nothing. With a heavy alcohol dose, lying down and leaving at once gives nothing,
     * and a night's sleep gives the hangover once: sleep deprivation, the hurt animation and sound
     * sent to the waking player, and the advancement. A second night's sleep without a new dose
     * gives nothing. A new dose allows the next hangover. A kava hangover grants no advancement.
     */
    static void hangoverGrantsAdvancement(GameTestHelper helper) {
        AdvancementHolder hangover = advancement(helper, "hangover");
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            sleep(helper, player, true);
            helper.assertFalse(done(player, hangover), "a night's sleep while sober grants hangover");
            assertSleepDeprivation(helper, player, 0, "a night's sleep while sober");

            dose(helper, player, "alcohol", PotencyTier.HEAVY);
            sleep(helper, player, false);
            helper.assertFalse(done(player, hangover), "lying down and leaving at once grants hangover");
            assertSleepDeprivation(helper, player, 0, "lying down and leaving at once");

            sentPackets(mock);
            sleep(helper, player, true);
            helper.assertTrue(done(player, hangover), "a night's sleep with a heavy alcohol dose grants hangover");
            assertSleepDeprivation(helper, player, HANGOVER_SLEEP_DEPRIVATION, "the hangover");
            List<Object> sent = sentPackets(mock);
            helper.assertTrue(sent.stream().anyMatch(packet -> packet instanceof ClientboundHurtAnimationPacket hurt && hurt.id() == player.getId()),
                    "the hangover sends the hurt animation to the waking player, sent " + sent);
            helper.assertTrue(sent.stream().anyMatch(packet -> packet instanceof ClientboundSoundPacket sound
                            && sound.getSound().value() == SoundEvents.PLAYER_HURT),
                    "the hangover sends the hurt sound to the waking player, sent " + sent);

            revoke(player, hangover);
            sleep(helper, player, true);
            helper.assertFalse(done(player, hangover), "a second night's sleep without a new dose grants hangover again");
            assertSleepDeprivation(helper, player, 0, "a second night's sleep without a new dose");

            dose(helper, player, "alcohol", PotencyTier.HEAVY);
            // A relog between the dose and the night's sleep keeps the new dose's hangover.
            DrugProperties properties = DrugProperties.of(player);
            properties.fromNbt(properties.toNbt());
            sleep(helper, player, true);
            helper.assertTrue(done(player, hangover), "a night's sleep after a new heavy alcohol dose and a relog grants hangover again");
            assertSleepDeprivation(helper, player, HANGOVER_SLEEP_DEPRIVATION, "the hangover after a new dose");

            revoke(player, hangover);
            dose(helper, player, "kava", PotencyTier.HEAVY);
            sleep(helper, player, true);
            assertSleepDeprivation(helper, player, HANGOVER_SLEEP_DEPRIVATION, "the kava hangover");
            helper.assertFalse(done(player, hangover), "a kava hangover grants hangover");
        }
        helper.succeed();
    }

    /**
     * Drinking the icon stack of each drink advancement grants that advancement. Each icon is a
     * full wooden mug whose fluid state matches its advancement.
     */
    static void drinkIconsGrantTheirAdvancement(GameTestHelper helper) {
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            for (String path : DRINK_ADVANCEMENTS) {
                AdvancementHolder holder = advancement(helper, path);
                ItemStack icon = holder.value().display()
                        .orElseThrow(() -> helper.assertionException(path + " has no display"))
                        .getIcon().copy();
                helper.assertFalse(done(player, holder), path + " is granted before its icon is drunk");
                drink(helper, player, icon, path + " icon");
                helper.assertTrue(done(player, holder), "drinking the icon of " + path + " grants it");
            }
        }
        helper.succeed();
    }

    private static RegistryCoverageTests.MockServerPlayer joined(GameTestHelper helper) {
        RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper);
        ItemDoseTests.reset(mock.player());
        return mock;
    }

    private static AdvancementHolder advancement(GameTestHelper helper, String path) {
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(OrangeSunshine.id(path));
        if (holder == null) {
            throw helper.assertionException("advancement " + OrangeSunshine.id(path) + " is not loaded");
        }
        return holder;
    }

    private static boolean done(ServerPlayer player, AdvancementHolder holder) {
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /**
     * Final review C M-1: the three drying advancements ("Dry cannabis buds", "Dry red/brown magic
     * mushrooms") trigger when the dried item enters the inventory. The cannabis one used
     * {@code consume_item} of an item nobody can eat, and the shroom ones fired on the fresh shroom.
     */
    static void dryingAdvancementsNeedDriedItems(GameTestHelper helper) {
        java.util.Map<String, String> expected = java.util.Map.of(
                "dry_cannabis_buds", "orangesunshine:dried_weed_bud",
                "dry_red_mushroom", "orangesunshine:dried_red_shrooms",
                "dry_brown_mushroom", "orangesunshine:dried_brown_shrooms");
        expected.forEach((advancement, item) -> {
            com.google.gson.JsonObject criteria = RegistryCoverageTests.readModJson("data/orangesunshine/advancement/" + advancement + ".json")
                    .orElseThrow(() -> helper.assertionException("no advancement " + advancement))
                    .getAsJsonObject().getAsJsonObject("criteria");
            for (var criterion : criteria.entrySet()) {
                com.google.gson.JsonObject value = criterion.getValue().getAsJsonObject();
                helper.assertValueEqual("minecraft:inventory_changed", value.get("trigger").getAsString(), advancement + " trigger");
                String items = value.getAsJsonObject("conditions").getAsJsonArray("items").get(0).getAsJsonObject().get("items").getAsString();
                helper.assertValueEqual(item, items, advancement + " item");
            }
        });
        helper.succeed();
    }

    private static void revoke(ServerPlayer player, AdvancementHolder holder) {
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        for (String criterion : progress.getCompletedCriteria()) {
            player.getAdvancements().revoke(holder, criterion);
        }
    }

    /** One dose of {@code substance} at {@code tier} on its first route, through {@link DoseEngine#applyDose}. */
    private static void dose(GameTestHelper helper, ServerPlayer player, String substance, PotencyTier tier) {
        int s = SubstanceManager.current().indexOf(OrangeSunshine.id(substance));
        helper.assertTrue(s >= 0, substance + " is a substance");
        Route route = SubstanceManager.current().get(s).routes().get(0).route();
        DoseEngine.applyDose(player, new DoseLookup(s, route, tier, List.of()));
    }

    /** The player drinks a full wooden mug of red grapes with the given state, through the item's own use. */
    private static void drink(GameTestHelper helper, ServerPlayer player, int fermentation, int maturation) {
        CompoundTag attributes = new CompoundTag();
        attributes.putInt("fermentation", fermentation);
        attributes.putInt("maturation", maturation);
        ItemStack mug = MachineTests.filled(PSItems.WOODEN_MUG, PSFluids.RED_GRAPES, attributes);
        drink(helper, player, mug, "the mug of red grapes (fermentation " + fermentation + ", maturation " + maturation + ")");
    }

    /** The player drinks {@code mug} through the item's own use. */
    private static void drink(GameTestHelper helper, ServerPlayer player, ItemStack mug, String name) {
        int before = FluidContainer.of(mug).getLevel(mug);
        player.getFoodData().setFoodLevel(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, mug);
        ItemStack after = mug.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(FluidContainer.of(after).getLevel(after) < before, name + " was not drunk");
    }

    /**
     * Lies the player down where it stands and wakes it up. A long sleep is one that vanilla counts
     * toward skipping the night ({@code Player.isSleepingLongEnough}, sleep counter 100): a wake
     * as the night skip does it ({@code stopSleepInBed(false, false)}) leaves the counter at 100,
     * and lying down again with {@code startSleeping} keeps it. Each call ends with the counter at 0.
     */
    private static void sleep(GameTestHelper helper, ServerPlayer player, boolean longEnough) {
        if (longEnough) {
            player.startSleeping(player.blockPosition());
            player.stopSleepInBed(false, false);
        }
        player.startSleeping(player.blockPosition());
        helper.assertTrue(player.isSleepingLongEnough() == longEnough,
                "the player is sleeping long enough: expected " + longEnough + ", sleep counter " + player.getSleepTimer());
        player.stopSleepInBed(true, true);
        helper.assertFalse(player.isSleeping(), "the player is still sleeping");
    }

    private static void assertSleepDeprivation(GameTestHelper helper, ServerPlayer player, double expected, String after) {
        double value = ((SimpleDrug) DrugProperties.of(player).getDrug(DrugType.SLEEP_DEPRIVATION)).getDesiredValue();
        helper.assertTrue(Math.abs(value - expected) < 1e-6, "sleep deprivation after " + after + ": expected " + expected + ", got " + value);
    }

    /** The packets sent to the mock player since the last call. */
    private static List<Object> sentPackets(RegistryCoverageTests.MockServerPlayer mock) {
        mock.channel().flushOutbound();
        List<Object> sent = new ArrayList<>();
        Object packet;
        while ((packet = mock.channel().readOutbound()) != null) {
            sent.add(packet);
        }
        return sent;
    }
}
