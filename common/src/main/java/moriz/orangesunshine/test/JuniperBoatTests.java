package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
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
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests for the juniper boats (ruling P3-R33): feature spec section 6 gives
 * {@code juniper_boat} and {@code juniper_chest_boat} the use "boat".
 */
final class JuniperBoatTests {
    static final String BOAT = "juniper_boat_places_on_water";
    static final String CHEST_BOAT = "juniper_chest_boat_keeps_its_chest";
    static final String TAGS = "juniper_boats_have_vanilla_boat_tags";
    static final String DISPENSER = "dispenser_places_juniper_boats";

    /** Ticks after the redstone block until a dispenser has fired: vanilla schedules it 4 ticks after the power. */
    private static final int DISPENSE_DELAY = 6;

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

    /**
     * Vanilla parity (Task 13b minor M-1): {@code juniper_boat} is in the item tag
     * {@code #minecraft:boats} and its entity in {@code #minecraft:boat}; {@code juniper_chest_boat}
     * is in {@code #minecraft:chest_boats} (and through it in {@code #minecraft:boats}), and its
     * entity is not in {@code #minecraft:boat}, like the vanilla chest boats. Both burn as long as
     * an oak boat, which vanilla gives every item of {@code #minecraft:boats}.
     */
    static void juniperBoatsHaveVanillaBoatTags(GameTestHelper helper) {
        Item boat = item(helper, "juniper_boat");
        Item chestBoat = item(helper, "juniper_chest_boat");
        List<String> problems = new ArrayList<>();
        check(problems, boat.builtInRegistryHolder().is(ItemTags.BOATS), "juniper_boat is in #minecraft:boats");
        check(problems, chestBoat.builtInRegistryHolder().is(ItemTags.CHEST_BOATS), "juniper_chest_boat is in #minecraft:chest_boats");
        check(problems, chestBoat.builtInRegistryHolder().is(ItemTags.BOATS), "juniper_chest_boat is in #minecraft:boats");
        check(problems, !boat.builtInRegistryHolder().is(ItemTags.CHEST_BOATS), "juniper_boat is not in #minecraft:chest_boats");
        check(problems, entityType(helper, "juniper_boat").is(EntityTypeTags.BOAT), "entity juniper_boat is in #minecraft:boat");
        check(problems, !entityType(helper, "juniper_chest_boat").is(EntityTypeTags.BOAT),
                "entity juniper_chest_boat is not in #minecraft:boat (vanilla chest boats are not)");
        FuelValues fuel = helper.getLevel().fuelValues();
        int oak = fuel.burnDuration(new ItemStack(Items.OAK_BOAT));
        check(problems, fuel.burnDuration(new ItemStack(boat)) == oak, "juniper_boat burns " + oak + " ticks like an oak boat, burns "
                + fuel.burnDuration(new ItemStack(boat)));
        check(problems, fuel.burnDuration(new ItemStack(chestBoat)) == fuel.burnDuration(new ItemStack(Items.OAK_CHEST_BOAT)),
                "juniper_chest_boat burns like an oak chest boat, burns " + fuel.burnDuration(new ItemStack(chestBoat)));
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Vanilla parity (Task 13b minor M-1): a powered dispenser that faces water places a
     * {@code juniper_boat} or {@code juniper_chest_boat} entity on it and keeps no item, as it
     * does with a vanilla boat. Without a boat dispense behavior it would drop the item.
     */
    static void dispenserPlacesJuniperBoats(GameTestHelper helper) {
        RegistryCoverageTests.clearArea(helper);
        List<String> paths = List.of("juniper_boat", "juniper_chest_boat");
        List<BlockPos> dispensers = List.of(new BlockPos(-1, 2, -1), new BlockPos(-1, 2, 1));
        for (int i = 0; i < paths.size(); i++) {
            BlockPos dispenser = dispensers.get(i);
            helper.setBlock(dispenser.east().below(), Blocks.STONE);
            helper.setBlock(dispenser.east(), Blocks.WATER);
            helper.setBlock(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
            DispenserBlockEntity entity = helper.getBlockEntity(dispenser, DispenserBlockEntity.class);
            entity.setItem(0, new ItemStack(item(helper, paths.get(i))));
            helper.setBlock(dispenser.above(), Blocks.REDSTONE_BLOCK);
        }
        helper.runAfterDelay(DISPENSE_DELAY, () -> {
            List<String> problems = new ArrayList<>();
            for (int i = 0; i < paths.size(); i++) {
                String path = paths.get(i);
                BlockPos dispenser = dispensers.get(i);
                AABB front = new AABB(helper.absolutePos(dispenser.east())).inflate(1);
                EntityType<?> type = entityType(helper, path);
                List<Entity> boats = helper.getLevel().getEntities((Entity) null, front, entity -> entity.getType() == type);
                List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, front);
                check(problems, boats.size() == 1, "the dispenser places one " + path + " on the water, found " + boats);
                check(problems, dropped.isEmpty(), "the dispenser drops no " + path + " item, dropped " + dropped);
                check(problems, helper.getBlockEntity(dispenser, DispenserBlockEntity.class).isEmpty(), "the " + path + " dispenser is empty");
            }
            helper.getLevel().getEntities((Entity) null, new AABB(helper.absolutePos(SPOT)).inflate(3),
                    entity -> !(entity instanceof Player)).forEach(Entity::discard);
            RegistryCoverageTests.clearArea(helper);
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }

    private static void check(List<String> problems, boolean ok, String expectation) {
        if (!ok) {
            problems.add("expected: " + expectation);
        }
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
