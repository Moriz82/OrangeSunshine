package moriz.orangesunshine.mixin;

import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Calls the private fire odds getters of {@link FireBlock}, for the flammability GameTest. Fire
 * spread reads these getters on both loaders: Fabric API's flammable block registry hooks them,
 * and NeoForge's default {@code IBlockExtension} flammability calls them.
 */
@Mixin(FireBlock.class)
public interface FireBlockInvoker {
    @Invoker("getIgniteOdds")
    int orangesunshine$getIgniteOdds(BlockState state);

    @Invoker("getBurnOdds")
    int orangesunshine$getBurnOdds(BlockState state);
}
