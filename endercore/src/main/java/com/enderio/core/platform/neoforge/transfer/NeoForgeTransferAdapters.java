package com.enderio.core.platform.neoforge.transfer;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.common.transfer.IItemHandlerModifiable;
import com.enderio.core.common.transfer.StateSnapshotter;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Bridges Ender IO's simulate/execute transfer interfaces and NeoForge's transactional transfer API.
 * <p>
 * This is the only place Ender IO code talks to the loader's transfer API directly. Shared code reaches it through
 * {@link com.enderio.core.platform.Services#TRANSFER}; a Fabric port adds an equivalent class targeting Fabric's
 * {@code Storage} API. Moved here from {@code com.enderio.core.common.transfer.TransferAdapters}, which remains as a
 * deprecated facade for code that still uses NeoForge capabilities directly.
 * <p>
 * Ender IO handlers apply changes immediately and are rolled back from a snapshot if the transaction is aborted.
 * Change callbacks on the handler therefore also fire for transfers that are later rolled back.
 */
public final class NeoForgeTransferAdapters {
    private NeoForgeTransferAdapters() {
    }

    // region Ender IO -> NeoForge

    /**
     * Expose an item handler to other mods.
     */
    public static ResourceHandler<ItemResource> toResourceHandler(IItemHandlerModifiable handler) {
        return new ItemHandlerResourceHandler<>(handler, journalFor(handler, () -> StateSnapshotter.of(handler)));
    }

    /**
     * Expose a view of a modifiable item handler to other mods, e.g. a sided view applying IO rules.
     *
     * @param view    the handler other mods interact with.
     * @param backing the inventory behind {@code view}, snapshotted to roll back aborted transactions.
     */
    public static ResourceHandler<ItemResource> toResourceHandler(IItemHandler view, IItemHandlerModifiable backing) {
        return new ItemHandlerResourceHandler<>(view, journalFor(backing, () -> StateSnapshotter.of(backing)));
    }

    /**
     * Expose an item handler to other mods.
     *
     * @param view  the handler other mods interact with. May restrict access (e.g. per-side IO rules).
     * @param state captures the state behind {@code view}, used to roll back aborted transactions.
     *              Pass the same object for every view of the same state, typically the state's owner.
     */
    public static <S> ResourceHandler<ItemResource> toResourceHandler(IItemHandler view, StateSnapshotter<S> state) {
        return new ItemHandlerResourceHandler<>(view, journalFor(state, () -> state));
    }

    /**
     * Expose a fluid handler to other mods.
     *
     * @param state see {@link #toResourceHandler(IItemHandler, StateSnapshotter)}.
     */
    public static <S> ResourceHandler<FluidResource> toFluidResourceHandler(IFluidHandler view, StateSnapshotter<S> state) {
        return new FluidHandlerResourceHandler<>(view, journalFor(state, () -> state));
    }

    /**
     * Expose an energy storage to other mods.
     *
     * @param state see {@link #toResourceHandler(IItemHandler, StateSnapshotter)}.
     */
    public static <S> EnergyHandler toEnergyHandler(IEnergyStorage view, StateSnapshotter<S> state) {
        return new EnergyStorageEnergyHandler<>(view, journalFor(state, () -> state));
    }

    @Nullable
    public static ResourceHandler<ItemResource> exposeItems(@Nullable IItemHandler view, IItemHandlerModifiable backing) {
        return view != null ? toResourceHandler(view, backing) : null;
    }

    @Nullable
    public static ResourceHandler<ItemResource> exposeItems(@Nullable IItemHandler view, StateSnapshotter<?> state) {
        return view != null ? toResourceHandler(view, state) : null;
    }

    @Nullable
    public static ResourceHandler<FluidResource> exposeFluids(@Nullable IFluidHandler view, StateSnapshotter<?> state) {
        return view != null ? toFluidResourceHandler(view, state) : null;
    }

    @Nullable
    public static EnergyHandler exposeEnergy(@Nullable IEnergyStorage view, StateSnapshotter<?> state) {
        return view != null ? toEnergyHandler(view, state) : null;
    }

    /**
     * One journal per piece of state. Transactions close journals in the order they were added, so two journals over
     * the same state would restore the wrong snapshot on abort. Adapters are created per capability query, so the
     * journal is shared through this cache. Values are weak: a journal only needs to live while an adapter or an open
     * transaction references it.
     */
    private static final Map<Object, WeakReference<Journal<?>>> JOURNALS = Collections.synchronizedMap(new WeakHashMap<>());

    @SuppressWarnings("unchecked")
    private static <S> Journal<S> journalFor(Object key, Supplier<StateSnapshotter<S>> state) {
        synchronized (JOURNALS) {
            var ref = JOURNALS.get(key);
            Journal<?> journal = ref != null ? ref.get() : null;
            if (journal == null) {
                journal = new Journal<>(state.get());
                JOURNALS.put(key, new WeakReference<>(journal));
            }

            return (Journal<S>) journal;
        }
    }

    private static final class Journal<S> extends SnapshotJournal<S> {
        private final StateSnapshotter<S> state;

        private Journal(StateSnapshotter<S> state) {
            this.state = state;
        }

        @Override
        protected S createSnapshot() {
            return state.createSnapshot();
        }

        @Override
        protected void revertToSnapshot(S snapshot) {
            state.revertToSnapshot(snapshot);
        }
    }

    private record ItemHandlerResourceHandler<S>(IItemHandler view, Journal<S> journal) implements ResourceHandler<ItemResource> {
        @Override
        public int size() {
            return view.getSlots();
        }

        @Override
        public ItemResource getResource(int index) {
            return ItemResource.of(view.getStackInSlot(index));
        }

        @Override
        public long getAmountAsLong(int index) {
            return view.getStackInSlot(index).getCount();
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            int limit = view.getSlotLimit(index);
            return resource.isEmpty() ? limit : Math.min(limit, resource.getMaxStackSize());
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return view.isItemValid(index, resource.toStack());
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0) {
                return 0;
            }

            ItemStack remainder = view.insertItem(index, resource.toStack(amount), true);
            int inserted = amount - remainder.getCount();
            if (inserted > 0) {
                journal.updateSnapshots(transaction);
                view.insertItem(index, resource.toStack(inserted), false);
            }

            return inserted;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0 || !resource.matches(view.getStackInSlot(index))) {
                return 0;
            }

            ItemStack simulated = view.extractItem(index, amount, true);
            if (simulated.isEmpty() || !resource.matches(simulated)) {
                return 0;
            }

            journal.updateSnapshots(transaction);
            return view.extractItem(index, simulated.getCount(), false).getCount();
        }
    }

    /**
     * Ender IO fluid handlers fill and drain across all of their tanks, so the handler-wide operations do the work.
     * Index-specific operations are only honoured for index 0, so callers looping over every index don't repeat the transfer.
     */
    private record FluidHandlerResourceHandler<S>(IFluidHandler view, Journal<S> journal) implements ResourceHandler<FluidResource> {
        @Override
        public int size() {
            return view.getTanks();
        }

        @Override
        public FluidResource getResource(int index) {
            return FluidResource.of(view.getFluidInTank(index));
        }

        @Override
        public long getAmountAsLong(int index) {
            return view.getFluidInTank(index).getAmount();
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return view.getTankCapacity(index);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return view.isFluidValid(index, resource.toStack(1));
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return index == 0 ? insert(resource, amount, transaction) : 0;
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0) {
                return 0;
            }

            int filled = view.fill(resource.toStack(amount), IFluidHandler.FluidAction.SIMULATE);
            if (filled > 0) {
                journal.updateSnapshots(transaction);
                filled = view.fill(resource.toStack(filled), IFluidHandler.FluidAction.EXECUTE);
            }

            return filled;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return index == 0 ? extract(resource, amount, transaction) : 0;
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0) {
                return 0;
            }

            FluidStack simulated = view.drain(resource.toStack(amount), IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty() || !resource.matches(simulated)) {
                return 0;
            }

            journal.updateSnapshots(transaction);
            return view.drain(simulated, IFluidHandler.FluidAction.EXECUTE).getAmount();
        }
    }

    private record EnergyStorageEnergyHandler<S>(IEnergyStorage view, Journal<S> journal) implements EnergyHandler {
        @Override
        public long getAmountAsLong() {
            return view.getEnergyStored();
        }

        @Override
        public long getCapacityAsLong() {
            return view.getMaxEnergyStored();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            int received = view.receiveEnergy(amount, true);
            if (received > 0) {
                journal.updateSnapshots(transaction);
                received = view.receiveEnergy(received, false);
            }

            return received;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            int extracted = view.extractEnergy(amount, true);
            if (extracted > 0) {
                journal.updateSnapshots(transaction);
                extracted = view.extractEnergy(extracted, false);
            }

            return extracted;
        }
    }

    // endregion

    // region NeoForge -> Ender IO

    /**
     * Wrap another mod's item handler.
     * <p>
     * For handlers created by {@link #toResourceHandler}, operations made outside of any transaction go straight to
     * the underlying Ender IO handler. Inside a transaction they go through the adapter so they can be rolled back.
     */
    public static IItemHandler fromResourceHandler(ResourceHandler<ItemResource> handler) {
        return new ResourceHandlerItemHandler(handler);
    }

    /**
     * Wrap another mod's fluid handler. See {@link #fromResourceHandler} for how Ender IO's own adapters are handled.
     */
    public static IFluidHandler fromFluidResourceHandler(ResourceHandler<FluidResource> handler) {
        return new ResourceHandlerFluidHandler(handler);
    }

    /**
     * Wrap another mod's energy handler. See {@link #fromResourceHandler} for how Ender IO's own adapters are handled.
     */
    public static IEnergyStorage fromEnergyHandler(EnergyHandler handler) {
        return new EnergyHandlerEnergyStorage(handler);
    }

    /**
     * @return whether a transaction is open on this thread, in which case changes must be journaled.
     */
    private static boolean inTransaction() {
        return Transaction.getLifecycle() != Transaction.Lifecycle.NONE;
    }

    @Nullable
    public static IItemHandler wrapItems(@Nullable ResourceHandler<ItemResource> handler) {
        return handler != null ? fromResourceHandler(handler) : null;
    }

    @Nullable
    public static IFluidHandler wrapFluids(@Nullable ResourceHandler<FluidResource> handler) {
        return handler != null ? fromFluidResourceHandler(handler) : null;
    }

    @Nullable
    public static IEnergyStorage wrapEnergy(@Nullable EnergyHandler handler) {
        return handler != null ? fromEnergyHandler(handler) : null;
    }

    /**
     * @return the Ender IO energy storage behind {@code handler} if it was exposed through {@link #toEnergyHandler}, otherwise null.
     */
    @Nullable
    public static IEnergyStorage unwrapEnergy(@Nullable EnergyHandler handler) {
        return handler instanceof EnergyStorageEnergyHandler<?> adapter ? adapter.view() : null;
    }

    /**
     * @return the Ender IO energy storage behind a storage made by {@link #fromEnergyHandler}, if that handler was
     *         exposed through {@link #toEnergyHandler}; otherwise null.
     */
    @Nullable
    public static IEnergyStorage unwrapEnergyStorage(IEnergyStorage storage) {
        return storage instanceof EnergyHandlerEnergyStorage wrapper ? unwrapEnergy(wrapper.handler()) : null;
    }

    /**
     * Opens a transaction nested inside the thread's current transaction, or a root transaction if there is none.
     * Simulations are performed by closing the transaction without committing it.
     */
    @SuppressWarnings("deprecation")
    private static Transaction openTransaction() {
        return Transaction.open(Transaction.getCurrentOpenedTransaction());
    }

    private record ResourceHandlerItemHandler(ResourceHandler<ItemResource> handler) implements IItemHandler {
        @Override
        public int getSlots() {
            return handler.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return handler.getResource(slot).toStack(handler.getAmountAsInt(slot));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }

            if (handler instanceof ItemHandlerResourceHandler<?> adapter && !inTransaction()) {
                return adapter.view().insertItem(slot, stack, simulate);
            }

            try (var transaction = openTransaction()) {
                int inserted = handler.insert(slot, ItemResource.of(stack), stack.getCount(), transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return inserted == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
            }
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (handler instanceof ItemHandlerResourceHandler<?> adapter && !inTransaction()) {
                return adapter.view().extractItem(slot, amount, simulate);
            }

            ItemResource resource = handler.getResource(slot);
            if (amount <= 0 || resource.isEmpty()) {
                return ItemStack.EMPTY;
            }

            try (var transaction = openTransaction()) {
                int extracted = handler.extract(slot, resource, amount, transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return extracted > 0 ? resource.toStack(extracted) : ItemStack.EMPTY;
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            return handler.getCapacityAsInt(slot, handler.getResource(slot));
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return handler.isValid(slot, ItemResource.of(stack));
        }
    }

    private record ResourceHandlerFluidHandler(ResourceHandler<FluidResource> handler) implements IFluidHandler {
        @Override
        public int getTanks() {
            return handler.size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return handler.getResource(tank).toStack(handler.getAmountAsInt(tank));
        }

        @Override
        public int getTankCapacity(int tank) {
            return handler.getCapacityAsInt(tank, handler.getResource(tank));
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return handler.isValid(tank, FluidResource.of(stack));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }

            if (handler instanceof FluidHandlerResourceHandler<?> adapter && !inTransaction()) {
                return adapter.view().fill(resource, action);
            }

            try (var transaction = openTransaction()) {
                int filled = handler.insert(FluidResource.of(resource), resource.getAmount(), transaction);
                if (action.execute()) {
                    transaction.commit();
                }

                return filled;
            }
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }

            if (handler instanceof FluidHandlerResourceHandler<?> adapter && !inTransaction()) {
                return adapter.view().drain(resource, action);
            }

            return drain(FluidResource.of(resource), resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) {
                return FluidStack.EMPTY;
            }

            if (handler instanceof FluidHandlerResourceHandler<?> adapter && !inTransaction()) {
                return adapter.view().drain(maxDrain, action);
            }

            for (int i = 0; i < handler.size(); i++) {
                FluidResource resource = handler.getResource(i);
                if (!resource.isEmpty() && handler.getAmountAsLong(i) > 0) {
                    return drain(resource, maxDrain, action);
                }
            }

            return FluidStack.EMPTY;
        }

        private FluidStack drain(FluidResource resource, int amount, FluidAction action) {
            try (var transaction = openTransaction()) {
                int drained = handler.extract(resource, amount, transaction);
                if (action.execute()) {
                    transaction.commit();
                }

                return drained > 0 ? resource.toStack(drained) : FluidStack.EMPTY;
            }
        }
    }

    /**
     * NeoForge energy handlers don't advertise whether they accept or provide energy, so {@link #canExtract()} and
     * {@link #canReceive()} report whether a simulated 1 FE transfer would succeed (or the buffer is empty/full).
     */
    private record EnergyHandlerEnergyStorage(EnergyHandler handler) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            if (toReceive <= 0) {
                return 0;
            }

            if (handler instanceof EnergyStorageEnergyHandler<?> adapter && !inTransaction()) {
                return adapter.view().receiveEnergy(toReceive, simulate);
            }

            try (var transaction = openTransaction()) {
                int received = handler.insert(toReceive, transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return received;
            }
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            if (toExtract <= 0) {
                return 0;
            }

            if (handler instanceof EnergyStorageEnergyHandler<?> adapter && !inTransaction()) {
                return adapter.view().extractEnergy(toExtract, simulate);
            }

            try (var transaction = openTransaction()) {
                int extracted = handler.extract(toExtract, transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return extracted;
            }
        }

        @Override
        public int getEnergyStored() {
            return handler.getAmountAsInt();
        }

        @Override
        public int getMaxEnergyStored() {
            return handler.getCapacityAsInt();
        }

        @Override
        public boolean canExtract() {
            if (handler instanceof EnergyStorageEnergyHandler<?> adapter) {
                return adapter.view().canExtract();
            }

            return getEnergyStored() == 0 || extractEnergy(1, true) > 0;
        }

        @Override
        public boolean canReceive() {
            if (handler instanceof EnergyStorageEnergyHandler<?> adapter) {
                return adapter.view().canReceive();
            }

            return getEnergyStored() >= getMaxEnergyStored() || receiveEnergy(1, true) > 0;
        }
    }

    // endregion
}
