package moriz.orangesunshine.test;

import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.MashTubBlockEntity;
import moriz.orangesunshine.fluid.PSFluids;
import moriz.orangesunshine.fluid.container.Resovoir;
import moriz.orangesunshine.recipe.MashingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/** GameTests of the mash tub with hoppers (RC-14). */
final class MashTubTests {
    static final String HOPPER_EXTRA = "mash_tub_hopper_keeps_extra_ingredient";

    /** The recipe the test runs: seven potatoes in water make potato mash. */
    private static final String RECIPE = "fluids/mash_table_with_potato";
    private static final BlockPos TUB = new BlockPos(0, 1, 0);
    /** Ticks the test waits after the stew is done, so a hopper that still inserts would show it. */
    private static final int SETTLE_TICKS = 40;

    private MashTubTests() {
    }

    /**
     * A hopper above a mash tub of water holds one potato more than the recipe needs. The hopper
     * never ruins the batch (controller ruling, Task 8 fix round 1): the tank never turns into
     * slurry, the stew ends in the recipe's fluid, and the extra potato stays in the hopper.
     */
    static void mashTubHopperKeepsExtraIngredient(GameTestHelper helper) {
        MashingRecipe recipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, OrangeSunshine.id(RECIPE)))
                .map(holder -> holder.value() instanceof MashingRecipe mashing ? mashing : null)
                .orElseThrow(() -> helper.assertionException(RECIPE + " is not a loaded mashing recipe"));
        int needed = recipe.getIngredients().size();
        helper.assertTrue(recipe.getIngredients().stream().allMatch(ingredient -> ingredient.test(new ItemStack(Items.POTATO))),
                RECIPE + " needs only potatoes");

        RegistryCoverageTests.clearArea(helper);
        helper.setBlock(TUB, PSBlocks.MASH_TUB);
        MashTubBlockEntity tub = helper.getBlockEntity(TUB, MashTubBlockEntity.class);
        Resovoir tank = tub.getTank(Direction.UP);
        helper.assertTrue(tub.depositIngredient(MachineTests.filled(Items.BUCKET, recipe.getPoolFluid().fluid(),
                recipe.getPoolFluid().attributes())).getResult() == InteractionResult.SUCCESS, "the tub took no water");
        helper.setBlock(TUB.above(), Blocks.HOPPER);
        HopperBlockEntity hopper = helper.getBlockEntity(TUB.above(), HopperBlockEntity.class);
        hopper.setItem(0, new ItemStack(Items.POTATO, needed + 1));

        int[] ticks = new int[1];
        int[] settled = new int[1];
        TickSteps.run(helper, List.<TickSteps.Step>of(() -> {
            ticks[0]++;
            helper.assertFalse(tank.getFluidType() == PSFluids.SLURRY, "the tank turned into slurry after " + ticks[0]
                    + " ticks; the hopper holds " + hopper.getItem(0) + ", supplied " + tub.getSuppliedIngredients());
            return tank.getFluidType() == recipe.getOutputFluid().fluid();
        }, () -> {
            helper.assertFalse(tank.getFluidType() == PSFluids.SLURRY, "the tank turned into slurry after the stew");
            return ++settled[0] >= SETTLE_TICKS;
        }), () -> {
            helper.assertTrue(tank.getFluidType() == recipe.getOutputFluid().fluid(), "the tank holds "
                    + tank.getFluidType().getId() + " after the stew, expected " + recipe.getOutputFluid().fluid().getId());
            helper.assertTrue(hopper.getItem(0).is(Items.POTATO) && hopper.getItem(0).getCount() == 1,
                    "the hopper holds " + hopper.getItem(0) + ", expected the 1 extra potato");
            helper.assertTrue(tub.getSuppliedIngredients().isEmpty(), "the tub still has supplied ingredients "
                    + tub.getSuppliedIngredients());
            helper.succeed();
        });
    }
}
