package com.enderio.core.common.transfer;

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
 * Looks up the energy or fluid stored in an item stack through the loader's item capabilities.
 */
public final class ItemTransfer {
    private ItemTransfer() {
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
        return handler != null ? TransferAdapters.fromEnergyHandler(handler) : null;
    }

    /**
     * @return a fluid handler for a copy of the stack, or null if it has none.
     * The handler's {@link IFluidHandlerItem#getContainer()} reflects any change of item (e.g. bucket to water bucket).
     */
    @Nullable
    public static IFluidHandlerItem fluid(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }

        var access = new ContainerItemAccess(stack.copy());
        var handler = access.getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) {
            return null;
        }

        return new FluidHandlerItem(TransferAdapters.fromFluidResourceHandler(handler), access);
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
        private ItemStack container;

        private ContainerItemAccess(ItemStack container) {
            this.container = container;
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
                container = resource.toStack(amount);
                return amount;
            }

            if (resource.matches(container)) {
                updateSnapshots(transaction);
                container = container.copyWithCount(container.getCount() + amount);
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
            container = remaining > 0 ? container.copyWithCount(remaining) : ItemStack.EMPTY;
            return extracted;
        }

        @Override
        protected ItemStack createSnapshot() {
            return container.copy();
        }

        @Override
        protected void revertToSnapshot(ItemStack snapshot) {
            container = snapshot;
        }
    }
}
