package moriz.orangesunshine.fabric.platform;

import java.util.Optional;

import moriz.orangesunshine.fabric.transfer.VariantMarshal;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.platform.FluidContainerHelper;
import net.minecraft.world.item.ItemStack;

public final class FabricFluidContainerHelper implements FluidContainerHelper {
    @Override
    public Optional<FluidContainer> probeContents(ItemStack stack) {
        return VariantMarshal.probeContents(stack).map(FluidContainer.class::cast);
    }
}
