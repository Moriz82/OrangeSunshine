package moriz.orangesunshine.neoforge.platform;

import java.util.Optional;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.google.common.base.Suppliers;

import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.platform.FluidContainerHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Wraps the item fluid capability ({@link Capabilities.Fluid#ITEM}, the 21.11 name of
 * {@code Capabilities.FluidHandler.ITEM}) as a {@link FluidContainer}.
 * NeoForge and Orange Sunshine both measure fluid in millibuckets.
 */
public final class NeoForgeFluidContainerHelper implements FluidContainerHelper {
    @Override
    public Optional<FluidContainer> probeContents(ItemStack stack) {
        return Optional.of(stack)
                .filter(s -> View.of(s.copy()) != null)
                .map(ViewBasedFluidContainer::new);
    }

    /**
     * Holds the item in a one-slot handler, so the fluid handler can exchange the item (for example a filled bucket for an empty one).
     */
    private record View(ItemStacksResourceHandler slot, ResourceHandler<FluidResource> fluids) {
        @Nullable
        static View of(ItemStack stack) {
            if (stack.isEmpty()) {
                return null;
            }
            var slot = new ItemStacksResourceHandler(1);
            slot.set(0, ItemResource.of(stack), stack.getCount());
            var fluids = ItemAccess.forHandlerIndexStrict(slot, 0).getCapability(Capabilities.Fluid.ITEM);
            return fluids == null || fluids.size() == 0 ? null : new View(slot, fluids);
        }

        ItemStack stack() {
            return slot.getResource(0).toStack(slot.getAmountAsInt(0));
        }
    }

    private static final class ViewBasedFluidContainer implements FluidContainer {
        private final Item item;
        private final Supplier<MutableFluidContainer> blankView;
        private final Supplier<Item> empty;

        ViewBasedFluidContainer(ItemStack stack) {
            this.item = stack.getItem();
            this.blankView = Suppliers.memoize(() -> toMutable(item.getDefaultInstance()));
            this.empty = Suppliers.memoize(() -> toMutable(stack.copy()).drain(getMaxCapacity()).asStack().getItem());
        }

        @Override
        public MutableFluidContainer toMutable(ItemStack stack) {
            return new Mutable(this, View.of(stack.copy()));
        }

        @Override
        public SimpleFluid getFluid(ItemStack stack) {
            return toMutable(stack).getFluid();
        }

        @Override
        public int getLevel(ItemStack stack) {
            return toMutable(stack).getLevel();
        }

        @Override
        public int getMaxCapacity() {
            return blankView.get().getCapacity();
        }

        @Override
        public Item asEmpty() {
            return empty.get();
        }

        @Override
        public Item asItem() {
            return item;
        }
    }

    private static final class Mutable extends MutableFluidContainer {
        private View view;

        Mutable(ViewBasedFluidContainer container, View view) {
            super(container,
                    SimpleFluid.forVanilla(view.fluids().getResource(0).getFluid()),
                    view.fluids().getAmountAsInt(0),
                    FluidContainer.EMPTY_NBT,
                    FluidContainer.EMPTY_NBT
            );
            this.view = view;
        }

        @Override
        public MutableFluidContainer copy() {
            ItemStack stack = asStack();
            return View.of(stack.copy()) == null ? super.copy() : new ViewBasedFluidContainer(stack).toMutable(stack);
        }

        @Override
        public int getCapacity() {
            return view.fluids().getCapacityAsInt(0, view.fluids().getResource(0));
        }

        @Override
        public ItemStack asStack() {
            commitChanges();
            return view.stack();
        }

        @Override
        public MutableFluidContainer withAttributes(CompoundTag attributes) {
            return this;
        }

        private void commitChanges() {
            var fluids = view.fluids();
            FluidResource oldFluid = fluids.getResource(0);
            int oldLevel = fluids.getAmountAsInt(0);

            FluidResource newFluid = isEmpty() ? FluidResource.EMPTY : FluidResource.of(getFluid().getPhysical().getStandingFluid());
            int newLevel = isEmpty() ? 0 : getLevel();

            if (oldLevel != newLevel || !oldFluid.equals(newFluid)) {
                try (var transaction = Transaction.openRoot()) {
                    if (!oldFluid.isEmpty() && oldLevel > 0) {
                        fluids.extract(0, oldFluid, oldLevel, transaction);
                    }
                    if (!newFluid.isEmpty() && newLevel > 0) {
                        fluids.insert(0, newFluid, newLevel, transaction);
                    }
                    transaction.commit();
                }
                // The item may have changed, which invalidates the old handler.
                View refreshed = View.of(view.stack());
                if (refreshed != null) {
                    view = refreshed;
                }
            }
        }
    }
}
