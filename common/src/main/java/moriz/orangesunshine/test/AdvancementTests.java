package moriz.orangesunshine.test;

import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.MashTubBlockEntity;
import moriz.orangesunshine.entity.PSTradeOffers;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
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

    /** The dose-able substances of {@code all_drugs} (ruling P3-R43 Q2). */
    private static final List<String> ALL_DRUGS = List.of(
            "alcohol", "cannabis", "psilocybin", "nicotine", "cocaine",
            "caffeine", "bath_salts", "lsd", "kava", "mescaline");
    /** Maturations that the item shows as red grape wine: young, slightly aged, aged and well aged. */
    private static final int[] WINE_MATURATIONS = {1, 4, 8, 14};
    private static final String WHEAT_HOP_RECIPE = "fluids/mash_table_with_wheat_hop";
    private static final BlockPos TUB = new BlockPos(0, 1, 0);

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

    /** Waking up sober grants no hangover. Waking up with a heavy alcohol dose grants hangover. */
    static void hangoverGrantsAdvancement(GameTestHelper helper) {
        AdvancementHolder hangover = advancement(helper, "hangover");
        try (RegistryCoverageTests.MockServerPlayer mock = joined(helper)) {
            ServerPlayer player = mock.player();
            player.stopSleepInBed(true, true);
            helper.assertFalse(done(player, hangover), "waking up sober grants hangover");
            dose(helper, player, "alcohol", PotencyTier.HEAVY);
            player.stopSleepInBed(true, true);
            helper.assertTrue(done(player, hangover), "waking up with a heavy alcohol dose grants hangover");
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
        int before = FluidContainer.of(mug).getLevel(mug);
        player.getFoodData().setFoodLevel(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, mug);
        ItemStack after = mug.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(FluidContainer.of(after).getLevel(after) < before,
                "the mug of red grapes (fermentation " + fermentation + ", maturation " + maturation + ") was not drunk");
    }
}
