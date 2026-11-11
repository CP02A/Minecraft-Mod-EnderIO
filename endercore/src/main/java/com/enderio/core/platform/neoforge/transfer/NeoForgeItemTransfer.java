package com.enderio.core.platform.neoforge.transfer;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Looks up the energy or fluid stored in an item stack through NeoForge's item capabilities. Shared code uses
 * {@link com.enderio.core.common.transfer.ItemTransfer} or {@link com.enderio.core.platform.Services#TRANSFER}.
 */
public final class NeoForgeItemTransfer {
    private NeoForgeItemTransfer() {
    }

    /**
     * @return the stack's energy storage, operating directly on {@code stack}, or null if it has none.
     */
    @Nullable
    public static IEnergyStorage energy(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }

        var handler = ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM);
        return handler != null ? NeoForgeTransferAdapters.fromEnergyHandler(handler) : null;
    }

    /**
     * @return the stack's fluid handler, or null if it has none.
     * <p>
     * As with the old NeoForge handlers, changes are written to {@code stack} as long as the item stays the same.
     * If the item changes (e.g. bucket to water bucket), {@code stack} is left alone and
     * {@link IFluidHandlerItem#getContainer()} returns the new container.
     */
    @Nullable
    public static IFluidHandlerItem fluid(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }

        var access = new ContainerItemAccess(stack);
        var handler = access.getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) {
            return null;
        }

        return new FluidHandlerItem(NeoForgeTransferAdapters.fromFluidResourceHandler(handler), access);
    }

    /**
     * @return whether the stack exposes a fluid handler.
     */
    public static boolean hasFluidHandler(ItemStack stack) {
        return !stack.isEmpty() && ItemAccess.forStack(stack.copy()).getCapability(Capabilities.Fluid.ITEM) != null;
    }

    private record FluidHandlerItem(IFluidHandler delegate, ContainerItemAccess access) implements IFluidHandlerItem {
        @Override
        public ItemStack getContainer() {
            return access.container;
        }

        @Override
        public int getTanks() {
            return delegate.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return delegate.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return delegate.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return delegate.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return delegate.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return delegate.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return delegate.drain(maxDrain, action);
        }
    }

    /**
     * An item access over a single stack that may be replaced by a different item, with transaction support.
     */
    private static final class ContainerItemAccess extends SnapshotJournal<ItemStack> implements ItemAccess {
        private final ItemStack original;
        private ItemStack container;

        private ContainerItemAccess(ItemStack original) {
            this.original = original;
            this.container = original.copy();
        }

        private void setContainer(ItemStack newContainer) {
            this.container = newContainer;
            if (!newContainer.isEmpty() && newContainer.is(original.getItem())) {
                writeThrough(newContainer, original);
            }
        }

        /**
         * Make {@code target} hold the same count and components as {@code source}, which is the same item.
         */
        private static void writeThrough(ItemStack source, ItemStack target) {
            target.setCount(source.getCount());
            DataComponentPatch newPatch = source.getComponentsPatch();
            for (DataComponentType<?> type : target.getComponentsPatch().keySet()) {
                if (!newPatch.isPatched(type)) {
                    resetToPrototype(target, type);
                }
            }

            target.applyComponents(newPatch);
        }

        private static <T> void resetToPrototype(ItemStack stack, DataComponentType<T> type) {
            T prototypeValue = stack.getPrototype().get(type);
            if (prototypeValue != null) {
                stack.set(type, prototypeValue);
            } else {
                stack.remove(type);
            }
        }

        @Override
        public ItemResource getResource() {
            return ItemResource.of(container);
        }

        @Override
        public int getAmount() {
            return container.getCount();
        }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0) {
                return 0;
            }

            if (container.isEmpty()) {
                updateSnapshots(transaction);
                setContainer(resource.toStack(amount));
                return amount;
            }

            if (resource.matches(container)) {
                updateSnapshots(transaction);
                setContainer(container.copyWithCount(container.getCount() + amount));
                return amount;
            }

            return 0;
        }

        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0 || container.isEmpty() || !resource.matches(container)) {
                return 0;
            }

            int extracted = Math.min(amount, container.getCount());
            updateSnapshots(transaction);
            int remaining = container.getCount() - extracted;
            setContainer(remaining > 0 ? container.copyWithCount(remaining) : ItemStack.EMPTY);
            return extracted;
        }

        @Override
        protected ItemStack createSnapshot() {
            return container.copy();
        }

        @Override
        protected void revertToSnapshot(ItemStack snapshot) {
            setContainer(snapshot);
        }
    }
}
