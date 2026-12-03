package moriz.orangesunshine.fabric.transfer;

import java.util.Optional;
import java.util.function.Supplier;

import com.google.common.base.Suppliers;

import moriz.orangesunshine.fluid.FluidVolumes;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.fluid.container.FluidStore;
import moriz.orangesunshine.fluid.container.MutableFluidContainer;
import moriz.orangesunshine.fluid.physical.PlacedFluid;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.FullItemFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.InsertionOnlyStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Interop layer with Fabric's transfer api.
 */
public final class VariantMarshal {
    static void bootstrap() {
        FluidStorage.GENERAL_COMBINED_PROVIDER.register(context -> {
            if (context.getItemVariant().getItem() instanceof FluidContainer container) {
                MutableFluidContainer contents = MutableFluidContainer.of(context.getItemVariant().toStack());
                if (!contents.isEmpty()) {
                    return new FullItemFluidStorage(context, v -> ItemVariant.of(container.asEmpty()), packFluid(contents), contents.getLevel());
                }
            }
            return null;
        });
        FluidStorage.combinedItemApiProvider(Items.BUCKET).register(context -> new InsertionOnlyStorage<>() {
            @Override
            public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
                if (resource.getFluid() instanceof PlacedFluid) {
                    ItemStack stack = VariantMarshal.unpackFluid(context.getItemVariant(), resource, FluidVolumes.BUCKET).asStack();

                    if (context.exchange(ItemVariant.of(stack), 1, transaction) == 1) {
                        return FluidVolumes.BUCKET;
                    }
                }
                return 0;
            }
        });
    }

    public static FluidVariant packFluid(MutableFluidContainer contents) {
        return FluidVariant.of(contents.getFluid().getPhysical().getStandingFluid());
    }

    public static MutableFluidContainer unpackFluid(ItemVariant container, FluidVariant contents, long level) {
        return unpackFluid(container.toStack(), contents, level);
    }

    public static MutableFluidContainer unpackFluid(ItemStack container, FluidVariant contents, long level) {
        return MutableFluidContainer.of(container)
            .withFluid(SimpleFluid.forVanilla(contents.getFluid()))
            .withLevel((int)level)
            .withAttributes(FluidContainer.EMPTY_NBT);
    }

    public static Optional<ViewBasedFluidContainer> probeContents(ItemStack stack) {
        return Optional.of(stack).filter(s -> {
            var storage = FluidStorage.ITEM.find(s, ContainerItemContext.withConstant(s.copy()));
            return storage != null && storage.iterator().hasNext();
        }).map(ViewBasedFluidContainer::new);
    }

    public static class ViewBasedFluidContainer implements FluidContainer {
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
            var context = ContainerItemContext.withConstant(stack.copy());
            var storage = FluidStorage.ITEM.find(stack, context);
            var view = storage.iterator().next();
            return new Mutable(this, context, storage, view);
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

        private static class Mutable extends MutableFluidContainer {
            private final ContainerItemContext context;
            private final Storage<FluidVariant> storage;
            private StorageView<FluidVariant> view;

            Mutable(ViewBasedFluidContainer container, ContainerItemContext context, Storage<FluidVariant> storage, StorageView<FluidVariant> view) {
                super(container,
                        SimpleFluid.forVanilla(view.getResource().getFluid()),
                        (int)view.getAmount(),
                        EMPTY_NBT,
                        EMPTY_NBT
                );
                this.context = context;
                this.storage = storage;
                this.view = view;
            }

            @Override
            public MutableFluidContainer copy() {
                ItemStack stack = asStack();
                return probeContents(stack).map(i -> i.toMutable(stack)).orElseGet(super::copy);
            }

            @Override
            public int getCapacity() {
                return (int)view.getCapacity();
            }

            @Override
            public ItemStack asStack() {
                commitChanges();
                return context.getItemVariant().toStack((int)context.getAmount());
            }

            @Override
            public MutableFluidContainer withAttributes(CompoundTag attributes) {
                return this;
            }

            private void commitChanges() {
                long oldLevel = view.getAmount();
                FluidVariant oldFluid = view.getResource();

                long newLevel = getLevel();
                FluidVariant newFluid = FluidVariant.of(getFluid().getPhysical().getStandingFluid());

                if (oldLevel != newLevel || !oldFluid.equals(newFluid)) {
                    try (var transaction = Transaction.openOuter()) {
                        view.extract(oldFluid, oldLevel, transaction);
                        if (!isEmpty()) {
                            storage.insert(newFluid, newLevel, transaction);
                        }
                        view = storage.iterator().next();
                        transaction.commit();
                    }
                }
            }
        }
    }

    public interface StorageMarshal extends SingleSlotStorage<FluidVariant>, FluidStore {
        @Override
        default boolean isEmpty() {
            return getContents().isEmpty();
        }

        @Override
        default long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            SimpleFluid fluid = SimpleFluid.forVanilla(resource.getFluid());

            if (!isEmpty() && fluid != getContents().getFluid()) {
                return 0;
            }

            MutableFluidContainer inputContainer = VariantMarshal.unpackFluid(ItemVariant.of(Items.STONE), resource, maxAmount);
            deposit((int)maxAmount, inputContainer, null);
            return maxAmount - inputContainer.getLevel();
        }

        @Override
        default long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            if (SimpleFluid.forVanilla(resource.getFluid()) != getContents().getFluid()) {
                return 0;
            }

            MutableFluidContainer outputContainer = FluidContainer.UNLIMITED.toMutable(Items.STONE.getDefaultInstance());
            drain((int)maxAmount, outputContainer, null);
            return outputContainer.getLevel();
        }

        @Override
        default boolean isResourceBlank() {
            return isEmpty();
        }

        @Override
        default FluidVariant getResource() {
            return packFluid(getContents());
        }

        @Override
        default long getAmount() {
            return getLevel();
        }

        @Override
        default long getCapacity() {
            return getContents().getCapacity();
        }
    }
}
