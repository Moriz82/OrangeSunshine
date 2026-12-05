package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests for the juniper boats (ruling P3-R33): feature spec section 6 gives
 * {@code juniper_boat} and {@code juniper_chest_boat} the use "boat".
 */
final class JuniperBoatTests {
    static final String BOAT = "juniper_boat_places_on_water";
    static final String CHEST_BOAT = "juniper_chest_boat_keeps_its_chest";

    private static final BlockPos SPOT = RegistryCoverageTests.TARGET;
    /** The player stands this high above {@link #SPOT}, looking straight down. */
    private static final double PLAYER_HEIGHT = 2;
    private static final float LOOK_DOWN = 90F;
    /** A vehicle breaks when its damage, 10 per hit point, passes 40. */
    private static final float BREAKING_HIT = 5F;

    private JuniperBoatTests() {
    }

    /** A survival player uses {@code juniper_boat} on water: it places one juniper boat, which drops {@code juniper_boat} when broken. */
    static void juniperBoatPlacesOnWater(GameTestHelper helper) {
        Item boatItem = item(helper, "juniper_boat");
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(SPOT.below(), Blocks.STONE);
        helper.setBlock(SPOT, Blocks.WATER);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(SPOT).add(0, PLAYER_HEIGHT, 0)), 0F, LOOK_DOWN);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(boatItem));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        EntityType<?> type = entityType(helper, "juniper_boat");
        List<Entity> boats = entitiesOf(helper, type);
        helper.assertTrue(boats.size() == 1, "using juniper_boat on water places one orangesunshine:juniper_boat, found " + boats);
        helper.assertTrue(boats.get(0) instanceof Boat, "orangesunshine:juniper_boat is a vanilla Boat, got " + boats.get(0));
        helper.assertTrue(player.getMainHandItem().isEmpty(), "placing the boat uses up the juniper_boat item");

        List<ItemStack> drops = breakAndCollect(helper, boats.get(0), player);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(boatItem) && drops.get(0).getCount() == 1,
                "a broken juniper boat drops one juniper_boat, dropped " + drops);
        RegistryCoverageTests.clearArea(helper);
        helper.succeed();
    }

    /** A juniper chest boat with one item in slot 0 drops {@code juniper_chest_boat} and that item when broken. */
    static void juniperChestBoatKeepsItsChest(GameTestHelper helper) {
        Item boatItem = item(helper, "juniper_chest_boat");
        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(SPOT.below(), Blocks.STONE);
        EntityType<?> type = entityType(helper, "juniper_chest_boat");
        Entity boat = helper.spawn(type, Vec3.atBottomCenterOf(SPOT));
        if (!(boat instanceof ChestBoat chest)) {
            throw helper.assertionException("orangesunshine:juniper_chest_boat is a vanilla ChestBoat, got " + boat);
        }
        chest.setItem(0, new ItemStack(Items.APPLE));

        List<ItemStack> drops = breakAndCollect(helper, boat, helper.makeMockPlayer(GameType.SURVIVAL));
        helper.assertTrue(drops.stream().filter(stack -> stack.is(boatItem)).mapToInt(ItemStack::getCount).sum() == 1,
                "a broken juniper chest boat drops one juniper_chest_boat, dropped " + drops);
        helper.assertTrue(drops.stream().filter(stack -> stack.is(Items.APPLE)).mapToInt(ItemStack::getCount).sum() == 1,
                "a broken juniper chest boat drops the apple in its chest, dropped " + drops);
        helper.assertTrue(drops.size() == 2, "a broken juniper chest boat drops only the boat and its chest contents, dropped " + drops);
        RegistryCoverageTests.clearArea(helper);
        helper.succeed();
    }

    /** Breaks {@code boat} with survival hits of {@code player} and returns the items dropped around {@link #SPOT}, which are removed. */
    private static List<ItemStack> breakAndCollect(GameTestHelper helper, Entity boat, Player player) {
        ServerLevel level = helper.getLevel();
        boat.hurtServer(level, level.damageSources().playerAttack(player), BREAKING_HIT);
        helper.assertTrue(boat.isRemoved(), "one survival hit of " + BREAKING_HIT + " breaks " + boat);
        List<ItemStack> drops = new ArrayList<>();
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, area(helper))) {
            drops.add(entity.getItem().copy());
            entity.discard();
        }
        return drops;
    }

    private static List<Entity> entitiesOf(GameTestHelper helper, EntityType<?> type) {
        return helper.getLevel().getEntities((Entity) null, area(helper), entity -> entity.getType() == type);
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(helper.absolutePos(SPOT)).inflate(2);
    }

    private static EntityType<?> entityType(GameTestHelper helper, String path) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(OrangeSunshine.id(path))
                .orElseThrow(() -> helper.assertionException("entity type orangesunshine:" + path + " is not registered"));
    }

    private static Item item(GameTestHelper helper, String path) {
        return BuiltInRegistries.ITEM.getOptional(OrangeSunshine.id(path))
                .orElseThrow(() -> helper.assertionException("item orangesunshine:" + path + " is not registered"));
    }
}
