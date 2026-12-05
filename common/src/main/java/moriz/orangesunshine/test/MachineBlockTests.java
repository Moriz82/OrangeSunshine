package moriz.orangesunshine.test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.block.BarrelBlock;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.BarrelBlockEntity;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.container.Resovoir;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.platform.PlatformHelper;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.screen.PSScreenHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** GameTests of how a player places and opens the mod's machine blocks. */
final class MachineBlockTests {
    static final String BARREL_LOOKING_DOWN = "barrel_placed_looking_down_faces_sideways";
    static final String VERTICAL_BARREL = "vertical_barrel_turns_sideways_on_use";

    private MachineBlockTests() {
    }

    /**
     * A barrel always faces sideways, toward the player who placed it, also when the player looks
     * straight down (RC-25, owner decision 2026-12-04). A right-click on the placed barrel then
     * opens the barrel screen. The test places one barrel for each horizontal direction the player
     * can look in. It records the menu that the barrel opens ({@link #recordMenus}) and creates it
     * on the server: the mock connection has no client, and NeoForge refuses its open-screen
     * payload on a connection that did not negotiate the channel.
     */
    static void barrelPlacedLookingDownFacesSideways(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = new BlockPos(0, 1, 0);
        BlockPos barrel = floor.above();
        PlatformHelper platform = Services.platform();
        List<MenuProvider> opened = new ArrayList<>();
        Services.overrideForTest(PlatformHelper.class, recordMenus(platform, opened));
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            for (Direction looking : Direction.Plane.HORIZONTAL) {
                RegistryCoverageTests.clearArea(helper);
                helper.setBlock(floor, Blocks.STONE);
                BlockPos floorPos = helper.absolutePos(floor);
                BlockPos barrelPos = helper.absolutePos(barrel);
                // Two blocks behind the barrel, looking straight down.
                Vec3 eyes = Vec3.atBottomCenterOf(barrelPos).relative(looking.getOpposite(), 2);
                player.snapTo(eyes.x, eyes.y, eyes.z, looking.toYRot(), 90);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PSItems.OAK_BARREL));
                InteractionResult placed = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.upFromBottomCenterOf(floorPos, 1), Direction.UP, floorPos, false)));
                helper.assertTrue(placed.consumesAction(), "placing the barrel while looking " + looking + " and down returned " + placed);

                BlockState state = helper.getBlockState(barrel);
                helper.assertTrue(state.getBlock() instanceof BarrelBlock, "a barrel stands on the floor, got " + state);
                helper.assertValueEqual(looking.getOpposite(), state.getValue(BarrelBlock.FACING),
                        "facing of the barrel placed while looking " + looking + " and down");

                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                opened.clear();
                InteractionResult used = state.useWithoutItem(level, player,
                        new BlockHitResult(Vec3.atCenterOf(barrelPos), looking.getOpposite(), barrelPos, false));
                helper.assertTrue(used.consumesAction(), "a right-click on the barrel returned " + used);
                helper.assertValueEqual(1, opened.size(), "menus opened by a right-click on the barrel");
                AbstractContainerMenu menu = opened.get(0).createMenu(1, player.getInventory(), player);
                helper.assertTrue(menu != null && menu.getType() == PSScreenHandlers.BARREL,
                        "a right-click on the barrel opens the barrel screen, got " + menu);
            }
        } finally {
            Services.overrideForTest(PlatformHelper.class, platform);
            RegistryCoverageTests.clearArea(helper);
        }
        helper.succeed();
    }

    /**
     * A barrel that a world already holds with a vertical {@code facing} (placed by the original
     * mod, or before RC-25) turns on a right-click to the horizontal direction opposite the
     * player, the same rule as placement, keeps its contents and opens the barrel screen (ruling
     * P3-R27). The test sets a barrel with {@code facing=down} for each horizontal direction the
     * player can stand in. It records the opened menu as {@link #barrelPlacedLookingDownFacesSideways} does.
     */
    static void verticalBarrelTurnsSidewaysOnUse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos barrel = new BlockPos(0, 2, 0);
        PlatformHelper platform = Services.platform();
        List<MenuProvider> opened = new ArrayList<>();
        Services.overrideForTest(PlatformHelper.class, recordMenus(platform, opened));
        try (RegistryCoverageTests.MockServerPlayer mock = RegistryCoverageTests.MockServerPlayer.join(helper)) {
            ServerPlayer player = mock.player();
            for (Direction looking : Direction.Plane.HORIZONTAL) {
                RegistryCoverageTests.clearArea(helper);
                helper.setBlock(barrel, PSBlocks.OAK_BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.DOWN));
                BlockPos barrelPos = helper.absolutePos(barrel);
                helper.getBlockEntity(barrel, BarrelBlockEntity.class).getTank(Direction.UP)
                        .deposit(MachineTests.filled(PSItems.FILLED_BUCKET, PSFluids.WHEAT_HOP, null));
                int contents = helper.getBlockEntity(barrel, BarrelBlockEntity.class).getTank(Direction.UP).getLevel();
                helper.assertTrue(contents > 0, "the barrel holds wheat_hop before the right-click");

                // Two blocks in front of the barrel, looking at it.
                Vec3 eyes = Vec3.atCenterOf(barrelPos).relative(looking.getOpposite(), 2);
                player.snapTo(eyes.x, eyes.y, eyes.z, looking.toYRot(), 0);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                opened.clear();
                InteractionResult used = helper.getBlockState(barrel).useWithoutItem(level, player,
                        new BlockHitResult(Vec3.atCenterOf(barrelPos), looking.getOpposite(), barrelPos, false));
                helper.assertTrue(used.consumesAction(), "a right-click on the facing=down barrel by a player looking "
                        + looking + " returned " + used);

                BlockState state = helper.getBlockState(barrel);
                helper.assertTrue(state.getBlock() == PSBlocks.OAK_BARREL, "the oak barrel is still there, got " + state);
                helper.assertValueEqual(looking.getOpposite(), state.getValue(BarrelBlock.FACING),
                        "facing of the facing=down barrel after a right-click by a player looking " + looking);
                Resovoir tank = helper.getBlockEntity(barrel, BarrelBlockEntity.class).getTank(Direction.UP);
                helper.assertTrue(tank.getFluidType() == PSFluids.WHEAT_HOP, "the turned barrel holds " + tank.getFluidType() + ", expected wheat_hop");
                helper.assertValueEqual(contents, tank.getLevel(), "fluid level of the turned barrel");
                helper.assertValueEqual(1, opened.size(), "menus opened by a right-click on the facing=down barrel");
                AbstractContainerMenu menu = opened.get(0).createMenu(1, player.getInventory(), player);
                helper.assertTrue(menu != null && menu.getType() == PSScreenHandlers.BARREL,
                        "a right-click on the facing=down barrel opens the barrel screen, got " + menu);
            }
        } finally {
            Services.overrideForTest(PlatformHelper.class, platform);
            RegistryCoverageTests.clearArea(helper);
        }
        helper.succeed();
    }

    /** {@code platform}, except that {@code openMenu} adds the menu provider to {@code opened} and sends nothing. */
    private static PlatformHelper recordMenus(PlatformHelper platform, List<MenuProvider> opened) {
        return (PlatformHelper) Proxy.newProxyInstance(PlatformHelper.class.getClassLoader(), new Class<?>[] {PlatformHelper.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("openMenu")) {
                        opened.add((MenuProvider) args[1]);
                        return null;
                    }
                    try {
                        return method.invoke(platform, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
