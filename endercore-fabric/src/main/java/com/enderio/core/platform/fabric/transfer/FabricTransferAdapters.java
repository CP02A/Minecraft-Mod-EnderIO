package com.enderio.core.platform.fabric.transfer;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.common.transfer.IItemHandlerModifiable;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedSlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Bridges Ender IO's simulate/execute transfer interfaces and Fabric's transactional APIs: the Fabric Transfer API
 * for items and fluids, Team Reborn Energy for energy (isolation rule 6). The Fabric counterpart of
 * {@code NeoForgeTransferAdapters}, with the same design:
 * <ul>
 *     <li>Ender IO handlers apply changes immediately; a {@link SnapshotParticipant} journal per piece of state
 *     rolls them back when the transaction aborts. Journals are shared per state object (see
 *     {@link #journalFor}).</li>
 *     <li>Wrapping one of our own adapters outside a transaction talks to the Ender IO handler directly.</li>
 *     <li>Fluids: 1 mB = 81 droplets. Ender IO handlers work in whole millibuckets, so requests are rounded down to
 *     whole millibuckets and only whole millibuckets are moved (a partial millibucket stays where it is).</li>
 * </ul>
 */
public final class FabricTransferAdapters {
    public static final long DROPLETS_PER_MB = FluidConstants.BUCKET / 1000;

    private FabricTransferAdapters() {
    }

    // region Conversions

    public static FluidVariant variant(FluidStack stack) {
        return stack.isEmpty() ? FluidVariant.blank() : FluidVariant.of(stack.getFluid(), stack.getComponentsPatch());
    }

    public static FluidStack stack(FluidVariant variant, long droplets) {
        int mb = toMillibuckets(droplets);
        return variant.isBlank() || mb <= 0 ? FluidStack.EMPTY
            : new FluidStack(variant.getFluid(), mb, variant.getComponentsPatch());
    }

    public static int toMillibuckets(long droplets) {
        return (int) Math.min(Integer.MAX_VALUE, droplets / DROPLETS_PER_MB);
    }

    public static long toDroplets(int millibuckets) {
        return Math.max(0, millibuckets) * DROPLETS_PER_MB;
    }

    private static int clampInt(long value) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, value));
    }

    // endregion

    // region Journals

    /**
     * One journal per piece of state. Two journals over the same state would restore the wrong snapshot on abort, and
     * adapters are created per lookup, so the journal is shared through this cache. Values are weak: a journal only
     * needs to live while an adapter or an open transaction references it.
     */
    private static final Map<Object, WeakReference<Journal<?>>> JOURNALS = Collections.synchronizedMap(new WeakHashMap<>());

    @SuppressWarnings("unchecked")
    static <S> Journal<S> journalFor(Object key, Supplier<StateSnapshotter<S>> state) {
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

    static final class Journal<S> extends SnapshotParticipant<S> {
        private final StateSnapshotter<S> state;

        private Journal(StateSnapshotter<S> state) {
            this.state = state;
        }

        @Override
        protected S createSnapshot() {
            return state.createSnapshot();
        }

        @Override
        protected void readSnapshot(S snapshot) {
            state.revertToSnapshot(snapshot);
        }
    }

    // endregion

    // region Ender IO -> Fabric

    public static SlottedStorage<ItemVariant> toStorage(IItemHandler view, IItemHandlerModifiable backing) {
        return new ItemHandlerStorage(view, journalFor(backing, () -> StateSnapshotter.of(backing)));
    }

    public static <S> SlottedStorage<ItemVariant> toStorage(IItemHandler view, StateSnapshotter<S> state) {
        return new ItemHandlerStorage(view, journalFor(state, () -> state));
    }

    public static <S> Storage<FluidVariant> toFluidStorage(IFluidHandler view, StateSnapshotter<S> state) {
        return new FluidHandlerStorage(view, journalFor(state, () -> state));
    }

    public static <S> EnergyStorage toEnergyStorage(IEnergyStorage view, StateSnapshotter<S> state) {
        return new EnergyHandlerStorage(view, journalFor(state, () -> state));
    }

    /**
     * @return the Ender IO energy storage behind {@code storage} if it was exposed by {@link #toEnergyStorage}.
     */
    @Nullable
    public static IEnergyStorage unwrapEnergy(@Nullable EnergyStorage storage) {
        return storage instanceof EnergyHandlerStorage adapter ? adapter.view : null;
    }

    /**
     * @return the Ender IO energy storage behind a handler made by {@link #fromEnergyStorage}, if the wrapped Team
     *         Reborn storage was exposed through {@link #toEnergyStorage}; otherwise null.
     */
    @Nullable
    public static IEnergyStorage unwrapEnergyStorage(IEnergyStorage storage) {
        return storage instanceof EnergyStorageHandler wrapper ? unwrapEnergy(wrapper.storage()) : null;
    }

    /**
     * Item handler slots as Fabric slots; storage-wide operations go through the slots in order, as Fabric's
     * combined storages do.
     */
    static final class ItemHandlerStorage extends CombinedSlottedStorage<ItemVariant, SingleSlotStorage<ItemVariant>> {
        final IItemHandler view;

        private ItemHandlerStorage(IItemHandler view, Journal<?> journal) {
            super(slots(view, journal));
            this.view = view;
        }

        private static List<SingleSlotStorage<ItemVariant>> slots(IItemHandler view, Journal<?> journal) {
            List<SingleSlotStorage<ItemVariant>> slots = new ArrayList<>(view.getSlots());
            for (int i = 0; i < view.getSlots(); i++) {
                slots.add(new ItemSlot(view, i, journal));
            }

            return slots;
        }
    }

    private record ItemSlot(IItemHandler view, int slot, Journal<?> journal) implements SingleSlotStorage<ItemVariant> {
        @Override
        public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            if (resource.isBlank() || maxAmount <= 0) {
                return 0;
            }

            int amount = clampInt(maxAmount);
            ItemStack remainder = view.insertItem(slot, resource.toStack(amount), true);
            int inserted = amount - remainder.getCount();
            if (inserted > 0) {
                journal.updateSnapshots(transaction);
                view.insertItem(slot, resource.toStack(inserted), false);
            }

            return inserted;
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            if (resource.isBlank() || maxAmount <= 0 || !resource.matches(view.getStackInSlot(slot))) {
                return 0;
            }

            ItemStack simulated = view.extractItem(slot, clampInt(maxAmount), true);
            if (simulated.isEmpty() || !resource.matches(simulated)) {
                return 0;
            }

            journal.updateSnapshots(transaction);
            return view.extractItem(slot, simulated.getCount(), false).getCount();
        }

        @Override
        public boolean isResourceBlank() {
            return view.getStackInSlot(slot).isEmpty();
        }

        @Override
        public ItemVariant getResource() {
            return ItemVariant.of(view.getStackInSlot(slot));
        }

        @Override
        public long getAmount() {
            return view.getStackInSlot(slot).getCount();
        }

        @Override
        public long getCapacity() {
            ItemStack stack = view.getStackInSlot(slot);
            int limit = view.getSlotLimit(slot);
            return stack.isEmpty() ? limit : Math.min(limit, stack.getMaxStackSize());
        }
    }

    /**
     * Ender IO fluid handlers fill and drain across all of their tanks, so the storage-wide operations do the work;
     * each tank's view extracts through them, restricted to the fluid in that tank.
     */
    static final class FluidHandlerStorage implements Storage<FluidVariant> {
        final IFluidHandler view;
        private final Journal<?> journal;

        private FluidHandlerStorage(IFluidHandler view, Journal<?> journal) {
            this.view = view;
            this.journal = journal;
        }

        @Override
        public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            int amount = toMillibuckets(maxAmount);
            if (resource.isBlank() || amount <= 0) {
                return 0;
            }

            int filled = view.fill(stack(resource, toDroplets(amount)), IFluidHandler.FluidAction.SIMULATE);
            if (filled > 0) {
                journal.updateSnapshots(transaction);
                filled = view.fill(stack(resource, toDroplets(filled)), IFluidHandler.FluidAction.EXECUTE);
            }

            return toDroplets(filled);
        }

        @Override
        public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            int amount = toMillibuckets(maxAmount);
            if (resource.isBlank() || amount <= 0) {
                return 0;
            }

            FluidStack simulated = view.drain(stack(resource, toDroplets(amount)), IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty() || !variant(simulated).equals(resource)) {
                return 0;
            }

            journal.updateSnapshots(transaction);
            return toDroplets(view.drain(simulated, IFluidHandler.FluidAction.EXECUTE).getAmount());
        }

        @Override
        public Iterator<StorageView<FluidVariant>> iterator() {
            List<StorageView<FluidVariant>> tanks = new ArrayList<>(view.getTanks());
            for (int i = 0; i < view.getTanks(); i++) {
                tanks.add(new TankView(this, i));
            }

            return tanks.iterator();
        }
    }

    private record TankView(FluidHandlerStorage storage, int tank) implements StorageView<FluidVariant> {
        @Override
        public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            return resource.equals(getResource()) ? storage.extract(resource, maxAmount, transaction) : 0;
        }

        @Override
        public boolean isResourceBlank() {
            return storage.view.getFluidInTank(tank).isEmpty();
        }

        @Override
        public FluidVariant getResource() {
            return variant(storage.view.getFluidInTank(tank));
        }

        @Override
        public long getAmount() {
            return toDroplets(storage.view.getFluidInTank(tank).getAmount());
        }

        @Override
        public long getCapacity() {
            return toDroplets(storage.view.getTankCapacity(tank));
        }
    }

    private static final class EnergyHandlerStorage implements EnergyStorage {
        private final IEnergyStorage view;
        private final Journal<?> journal;

        private EnergyHandlerStorage(IEnergyStorage view, Journal<?> journal) {
            this.view = view;
            this.journal = journal;
        }

        @Override
        public boolean supportsInsertion() {
            return view.canReceive();
        }

        @Override
        public long insert(long maxAmount, TransactionContext transaction) {
            int received = view.receiveEnergy(clampInt(maxAmount), true);
            if (received > 0) {
                journal.updateSnapshots(transaction);
                received = view.receiveEnergy(received, false);
            }

            return received;
        }

        @Override
        public boolean supportsExtraction() {
            return view.canExtract();
        }

        @Override
        public long extract(long maxAmount, TransactionContext transaction) {
            int extracted = view.extractEnergy(clampInt(maxAmount), true);
            if (extracted > 0) {
                journal.updateSnapshots(transaction);
                extracted = view.extractEnergy(extracted, false);
            }

            return extracted;
        }

        @Override
        public long getAmount() {
            return view.getEnergyStored();
        }

        @Override
        public long getCapacity() {
            return view.getMaxEnergyStored();
        }
    }

    // endregion

    // region Fabric -> Ender IO

    @Nullable
    public static IItemHandler wrapItems(@Nullable Storage<ItemVariant> storage) {
        return storage != null ? fromStorage(storage) : null;
    }

    @Nullable
    public static IFluidHandler wrapFluids(@Nullable Storage<FluidVariant> storage) {
        return storage != null ? fromFluidStorage(storage) : null;
    }

    @Nullable
    public static IEnergyStorage wrapEnergy(@Nullable EnergyStorage storage) {
        return storage != null ? fromEnergyStorage(storage) : null;
    }

    public static IItemHandler fromStorage(Storage<ItemVariant> storage) {
        return storage instanceof SlottedStorage<ItemVariant> slotted ? new SlottedStorageItemHandler(slotted)
            : new StorageItemHandler(storage);
    }

    public static IFluidHandler fromFluidStorage(Storage<FluidVariant> storage) {
        return new StorageFluidHandler(storage);
    }

    public static IEnergyStorage fromEnergyStorage(EnergyStorage storage) {
        return new EnergyStorageHandler(storage);
    }

    /**
     * Opens a transaction nested in the thread's current one, or an outer transaction if there is none. Simulations
     * close it without committing.
     */
    static Transaction openTransaction() {
        TransactionContext current = Transaction.getCurrentUnsafe();
        return current != null ? current.openNested() : Transaction.openOuter();
    }

    private static boolean inTransaction() {
        return Transaction.isOpen();
    }

    /**
     * Over a {@link SlottedStorage}: slots map 1:1.
     */
    private record SlottedStorageItemHandler(SlottedStorage<ItemVariant> storage) implements IItemHandler {
        @Override
        public int getSlots() {
            return storage.getSlotCount();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            SingleSlotStorage<ItemVariant> view = storage.getSlot(slot);
            return view.isResourceBlank() ? ItemStack.EMPTY : view.getResource().toStack(clampInt(view.getAmount()));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }

            if (storage instanceof ItemHandlerStorage adapter && !inTransaction()) {
                return adapter.view.insertItem(slot, stack, simulate);
            }

            try (Transaction transaction = openTransaction()) {
                long inserted = storage.getSlot(slot).insert(ItemVariant.of(stack), stack.getCount(), transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - (int) inserted);
            }
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (storage instanceof ItemHandlerStorage adapter && !inTransaction()) {
                return adapter.view.extractItem(slot, amount, simulate);
            }

            SingleSlotStorage<ItemVariant> view = storage.getSlot(slot);
            if (amount <= 0 || view.isResourceBlank()) {
                return ItemStack.EMPTY;
            }

            ItemVariant resource = view.getResource();
            try (Transaction transaction = openTransaction()) {
                long extracted = view.extract(resource, amount, transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return extracted > 0 ? resource.toStack((int) extracted) : ItemStack.EMPTY;
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            return clampInt(storage.getSlot(slot).getCapacity());
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.isEmpty()) {
                return false;
            }

            try (Transaction transaction = openTransaction()) {
                return storage.getSlot(slot).insert(ItemVariant.of(stack), 1, transaction) > 0;
            }
        }
    }

    /**
     * Over a storage without slots: one slot per view, plus a last empty slot for insertion. Insertion into any slot
     * inserts into the storage as a whole (Fabric storages decide where items go).
     */
    private record StorageItemHandler(Storage<ItemVariant> storage) implements IItemHandler {
        private List<StorageView<ItemVariant>> views() {
            List<StorageView<ItemVariant>> views = new ArrayList<>();
            for (StorageView<ItemVariant> view : storage) {
                views.add(view);
            }

            return views;
        }

        @Override
        public int getSlots() {
            return views().size() + (storage.supportsInsertion() ? 1 : 0);
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            List<StorageView<ItemVariant>> views = views();
            if (slot < 0 || slot >= views.size() || views.get(slot).isResourceBlank()) {
                return ItemStack.EMPTY;
            }

            StorageView<ItemVariant> view = views.get(slot);
            return view.getResource().toStack(clampInt(view.getAmount()));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }

            try (Transaction transaction = openTransaction()) {
                long inserted = storage.insert(ItemVariant.of(stack), stack.getCount(), transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - (int) inserted);
            }
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            List<StorageView<ItemVariant>> views = views();
            if (amount <= 0 || slot < 0 || slot >= views.size() || views.get(slot).isResourceBlank()) {
                return ItemStack.EMPTY;
            }

            StorageView<ItemVariant> view = views.get(slot);
            ItemVariant resource = view.getResource();
            try (Transaction transaction = openTransaction()) {
                long extracted = view.extract(resource, amount, transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return extracted > 0 ? resource.toStack((int) extracted) : ItemStack.EMPTY;
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            List<StorageView<ItemVariant>> views = views();
            return slot >= 0 && slot < views.size() ? clampInt(views.get(slot).getCapacity()) : 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.isEmpty()) {
                return false;
            }

            try (Transaction transaction = openTransaction()) {
                return storage.insert(ItemVariant.of(stack), 1, transaction) > 0;
            }
        }
    }

    private record StorageFluidHandler(Storage<FluidVariant> storage) implements IFluidHandler {
        private List<StorageView<FluidVariant>> views() {
            List<StorageView<FluidVariant>> views = new ArrayList<>();
            for (StorageView<FluidVariant> view : storage) {
                views.add(view);
            }

            return views;
        }

        @Override
        public int getTanks() {
            return views().size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            List<StorageView<FluidVariant>> views = views();
            if (tank < 0 || tank >= views.size() || views.get(tank).isResourceBlank()) {
                return FluidStack.EMPTY;
            }

            return stack(views.get(tank).getResource(), views.get(tank).getAmount());
        }

        @Override
        public int getTankCapacity(int tank) {
            List<StorageView<FluidVariant>> views = views();
            return tank >= 0 && tank < views.size() ? toMillibuckets(views.get(tank).getCapacity()) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (stack.isEmpty()) {
                return false;
            }

            try (Transaction transaction = openTransaction()) {
                return storage.insert(variant(stack), toDroplets(stack.getAmount()), transaction) > 0;
            }
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }

            if (storage instanceof FluidHandlerStorage adapter && !inTransaction()) {
                return adapter.view.fill(resource, action);
            }

            return toMillibuckets(moveWholeMillibuckets(
                (droplets, transaction) -> storage.insert(variant(resource), droplets, transaction),
                toDroplets(resource.getAmount()), action.execute()));
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }

            if (storage instanceof FluidHandlerStorage adapter && !inTransaction()) {
                return adapter.view.drain(resource, action);
            }

            return drain(variant(resource), resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) {
                return FluidStack.EMPTY;
            }

            if (storage instanceof FluidHandlerStorage adapter && !inTransaction()) {
                return adapter.view.drain(maxDrain, action);
            }

            for (StorageView<FluidVariant> view : views()) {
                if (!view.isResourceBlank() && view.getAmount() >= DROPLETS_PER_MB) {
                    return drain(view.getResource(), maxDrain, action);
                }
            }

            return FluidStack.EMPTY;
        }

        private FluidStack drain(FluidVariant resource, int mb, FluidAction action) {
            long drained = moveWholeMillibuckets(
                (droplets, transaction) -> storage.extract(resource, droplets, transaction), toDroplets(mb),
                action.execute());
            return stack(resource, drained);
        }

        /**
         * Ender IO handlers only see whole millibuckets, so only whole millibuckets may move: a storage holding or
         * accepting a partial millibucket would otherwise lose (drain) or gain (fill) up to 80 droplets per operation.
         * Tries {@code maxDroplets}, and if the storage moves a partial millibucket, retries with the whole
         * millibuckets it moved.
         *
         * @return the droplets moved (committed if {@code execute}), always a multiple of {@link #DROPLETS_PER_MB}.
         */
        private static long moveWholeMillibuckets(DropletTransfer transfer, long maxDroplets, boolean execute) {
            long whole;
            try (Transaction transaction = openTransaction()) {
                long moved = transfer.move(maxDroplets, transaction);
                whole = moved - moved % DROPLETS_PER_MB;
                if (moved == whole) {
                    if (execute && moved > 0) {
                        transaction.commit();
                    }

                    return moved;
                }
            }

            if (whole <= 0) {
                return 0;
            }

            try (Transaction transaction = openTransaction()) {
                long moved = transfer.move(whole, transaction);
                if (moved != whole) {
                    return 0;
                }

                if (execute) {
                    transaction.commit();
                }

                return moved;
            }
        }

        @FunctionalInterface
        private interface DropletTransfer {
            long move(long maxDroplets, TransactionContext transaction);
        }
    }

    /**
     * Team Reborn Energy storages advertise insertion/extraction support, which maps to canReceive/canExtract.
     */
    private record EnergyStorageHandler(EnergyStorage storage) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            if (toReceive <= 0) {
                return 0;
            }

            if (storage instanceof EnergyHandlerStorage adapter && !inTransaction()) {
                return adapter.view.receiveEnergy(toReceive, simulate);
            }

            try (Transaction transaction = openTransaction()) {
                long received = storage.insert(toReceive, transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return clampInt(received);
            }
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            if (toExtract <= 0) {
                return 0;
            }

            if (storage instanceof EnergyHandlerStorage adapter && !inTransaction()) {
                return adapter.view.extractEnergy(toExtract, simulate);
            }

            try (Transaction transaction = openTransaction()) {
                long extracted = storage.extract(toExtract, transaction);
                if (!simulate) {
                    transaction.commit();
                }

                return clampInt(extracted);
            }
        }

        @Override
        public int getEnergyStored() {
            return clampInt(storage.getAmount());
        }

        @Override
        public int getMaxEnergyStored() {
            return clampInt(storage.getCapacity());
        }

        @Override
        public boolean canExtract() {
            return storage.supportsExtraction();
        }

        @Override
        public boolean canReceive() {
            return storage.supportsInsertion();
        }
    }

    // endregion
}
