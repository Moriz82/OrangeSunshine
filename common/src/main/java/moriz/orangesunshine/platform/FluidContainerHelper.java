package moriz.orangesunshine.platform;

import java.util.Optional;

import moriz.orangesunshine.fluid.container.FluidContainer;
import net.minecraft.world.item.ItemStack;

/**
 * Interop with the loader's fluid transfer API.
 */
public interface FluidContainerHelper {
    /**
     * Returns a container view of an item that holds fluid through the loader's transfer API,
     * or empty if the loader exposes no fluid storage for the stack.
     */
    Optional<FluidContainer> probeContents(ItemStack stack);
}
