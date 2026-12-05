package moriz.orangesunshine.block;

import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.item.PSItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mature wheat and rye sometimes drop ergot fungus ({@code ergorot_infected_wheat}) when broken,
 * with the chance {@code balancing.substances.ergotDropChance} (feature spec judgment call 21,
 * L16). The block drop path ({@code BlockBehaviour.getDrops}) calls it.
 */
public final class ErgotDrop {
    private ErgotDrop() {
    }

    /** {@code drops} plus one ergot when {@code state} is mature wheat or rye and the chance hits, else {@code drops}. */
    public static List<ItemStack> addTo(BlockState state, ServerLevel level, List<ItemStack> drops) {
        if (!(state.is(Blocks.WHEAT) || state.is(PSBlocks.RYE_CROP))
                || !(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)
                || level.getRandom().nextFloat() >= OrangeSunshine.getConfig().balancing.substances.ergotDropChance) {
            return drops;
        }
        List<ItemStack> out = new ArrayList<>(drops);
        out.add(new ItemStack(PSItems.ERGOROT_INFECTED_WHEAT));
        return out;
    }
}
