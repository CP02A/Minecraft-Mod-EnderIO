package com.enderio.core.transfer;

import com.enderio.core.common.transfer.EnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.ItemStackHandler;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TransferAdaptersTests {

    /**
     * Item components are only bound once a server has loaded its registries.
     */
    @BeforeAll
    public static void startServer() {
        EphemeralTestServerProvider.grabServer();
    }

    // region Ender IO -> NeoForge

    @Test
    public void itemInsertIsRolledBackWhenTransactionAborts() {
        var inventory = new ItemStackHandler(2);
        var handler = NeoForgeTransferAdapters.toResourceHandler(inventory);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(10, handler.insert(0, ItemResource.of(Items.DIAMOND), 10, transaction));
            // Changes are visible inside the transaction.
            assertEquals(10, inventory.getStackInSlot(0).getCount());
        }

        assertTrue(inventory.getStackInSlot(0).isEmpty());
    }

    @Test
    public void itemInsertIsKeptWhenTransactionCommits() {
        var inventory = new ItemStackHandler(2);
        var handler = NeoForgeTransferAdapters.toResourceHandler(inventory);

        try (var transaction = Transaction.openRoot()) {
            handler.insert(0, ItemResource.of(Items.DIAMOND), 10, transaction);
            transaction.commit();
        }

        assertEquals(10, inventory.getStackInSlot(0).getCount());
    }

    @Test
    public void itemInsertRespectsStackLimits() {
        var inventory = new ItemStackHandler(1);
        var handler = NeoForgeTransferAdapters.toResourceHandler(inventory);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(64, handler.insert(0, ItemResource.of(Items.DIAMOND), 100, transaction));
            assertEquals(0, handler.insert(0, ItemResource.of(Items.DIAMOND), 1, transaction));
            assertEquals(0, handler.insert(0, ItemResource.of(Items.EMERALD), 1, transaction));
            transaction.commit();
        }

        assertEquals(64, inventory.getStackInSlot(0).getCount());
    }

    @Test
    public void itemExtractIsRolledBackWhenTransactionAborts() {
        var inventory = new ItemStackHandler(1);
        inventory.setStackInSlot(0, new ItemStack(Items.DIAMOND, 32));
        var handler = NeoForgeTransferAdapters.toResourceHandler(inventory);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(20, handler.extract(0, ItemResource.of(Items.DIAMOND), 20, transaction));
            assertEquals(0, handler.extract(0, ItemResource.of(Items.EMERALD), 1, transaction));
            assertEquals(12, inventory.getStackInSlot(0).getCount());
        }

        assertEquals(32, inventory.getStackInSlot(0).getCount());
    }

    @Test
    public void nestedAbortOnlyRollsBackInnerChanges() {
        var inventory = new ItemStackHandler(1);
        var handler = NeoForgeTransferAdapters.toResourceHandler(inventory);

        try (var outer = Transaction.openRoot()) {
            handler.insert(0, ItemResource.of(Items.DIAMOND), 5, outer);
            try (var inner = Transaction.open(outer)) {
                handler.insert(0, ItemResource.of(Items.DIAMOND), 7, inner);
                assertEquals(12, inventory.getStackInSlot(0).getCount());
            }

            assertEquals(5, inventory.getStackInSlot(0).getCount());
            outer.commit();
        }

        assertEquals(5, inventory.getStackInSlot(0).getCount());
    }

    @Test
    public void separateAdaptersOverSameInventoryRollBackTogether() {
        var inventory = new ItemStackHandler(2);
        // Capability queries create a fresh adapter each time; both must share one journal.
        var first = NeoForgeTransferAdapters.toResourceHandler(inventory);
        var second = NeoForgeTransferAdapters.toResourceHandler(new SidedView(inventory), inventory);

        try (var transaction = Transaction.openRoot()) {
            first.insert(0, ItemResource.of(Items.DIAMOND), 5, transaction);
            second.insert(0, ItemResource.of(Items.DIAMOND), 7, transaction);
            first.insert(1, ItemResource.of(Items.EMERALD), 3, transaction);
            assertEquals(12, inventory.getStackInSlot(0).getCount());
        }

        assertTrue(inventory.getStackInSlot(0).isEmpty());
        assertTrue(inventory.getStackInSlot(1).isEmpty());
    }

    @Test
    public void energyInsertIsRolledBackWhenTransactionAborts() {
        var storage = new EnergyStorage(1000, 100);
        var handler = NeoForgeTransferAdapters.toEnergyHandler(storage, StateSnapshotter.of(storage));

        try (var transaction = Transaction.openRoot()) {
            assertEquals(100, handler.insert(500, transaction));
            assertEquals(100, storage.getEnergyStored());
        }

        assertEquals(0, storage.getEnergyStored());

        try (var transaction = Transaction.openRoot()) {
            handler.insert(50, transaction);
            transaction.commit();
        }

        assertEquals(50, storage.getEnergyStored());
    }

    @Test
    public void fluidInsertIsRolledBackWhenTransactionAborts() {
        var tank = new SimpleTank(4000);
        var handler = NeoForgeTransferAdapters.toFluidResourceHandler(tank, tank);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(1000, handler.insert(FluidResource.of(Fluids.WATER), 1000, transaction));
            // Index-specific inserts on other tanks must not repeat the transfer.
            assertEquals(0, handler.insert(1, FluidResource.of(Fluids.WATER), 1000, transaction));
            assertEquals(1000, tank.getFluidInTank(0).getAmount());
        }

        assertTrue(tank.getFluidInTank(0).isEmpty());
    }

    // endregion

    // region NeoForge -> Ender IO

    @Test
    public void wrappedResourceHandlerSimulatesWithoutChanges() {
        var inventory = new ItemStackHandler(1);
        var wrapped = NeoForgeTransferAdapters.fromResourceHandler(NeoForgeTransferAdapters.toResourceHandler(inventory));

        ItemStack remainder = wrapped.insertItem(0, new ItemStack(Items.DIAMOND, 10), true);
        assertTrue(remainder.isEmpty());
        assertTrue(inventory.getStackInSlot(0).isEmpty());

        remainder = wrapped.insertItem(0, new ItemStack(Items.DIAMOND, 70), false);
        assertEquals(6, remainder.getCount());
        assertEquals(64, inventory.getStackInSlot(0).getCount());

        ItemStack extracted = wrapped.extractItem(0, 10, true);
        assertEquals(10, extracted.getCount());
        assertEquals(64, inventory.getStackInSlot(0).getCount());

        extracted = wrapped.extractItem(0, 10, false);
        assertEquals(10, extracted.getCount());
        assertEquals(54, inventory.getStackInSlot(0).getCount());
    }

    @Test
    public void wrappedResourceHandlerNestsInsideOpenTransaction() {
        var inventory = new ItemStackHandler(1);
        var wrapped = NeoForgeTransferAdapters.fromResourceHandler(NeoForgeTransferAdapters.toResourceHandler(inventory));

        // An outer transaction is aborted, so the "executed" insert inside it must also be undone.
        try (var outer = Transaction.openRoot()) {
            wrapped.insertItem(0, new ItemStack(Items.DIAMOND, 10), false);
            assertEquals(10, inventory.getStackInSlot(0).getCount());
        }

        assertTrue(inventory.getStackInSlot(0).isEmpty());
    }

    @Test
    public void wrappedEnergyHandlerReportsTransfers() {
        var storage = new EnergyStorage(1000, 100);
        var wrapped = NeoForgeTransferAdapters.fromEnergyHandler(NeoForgeTransferAdapters.toEnergyHandler(storage, StateSnapshotter.of(storage)));

        assertEquals(100, wrapped.receiveEnergy(500, true));
        assertEquals(0, storage.getEnergyStored());
        assertEquals(100, wrapped.receiveEnergy(500, false));
        assertEquals(100, storage.getEnergyStored());
        assertEquals(40, wrapped.extractEnergy(40, false));
        assertEquals(60, storage.getEnergyStored());
    }

    @Test
    public void wrappedFluidHandlerDrainsAnyFluid() {
        var tank = new SimpleTank(4000);
        tank.fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE);
        var wrapped = NeoForgeTransferAdapters.fromFluidResourceHandler(NeoForgeTransferAdapters.toFluidResourceHandler(tank, tank));

        FluidStack drained = wrapped.drain(1000, IFluidHandler.FluidAction.SIMULATE);
        assertEquals(1000, drained.getAmount());
        assertEquals(3000, tank.getFluidInTank(0).getAmount());

        drained = wrapped.drain(new FluidStack(Fluids.WATER, 5000), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(3000, drained.getAmount());
        assertTrue(tank.getFluidInTank(0).isEmpty());
    }

    // endregion

    /**
     * A pass-through view, standing in for a machine's sided inventory view.
     */
    private record SidedView(ItemStackHandler master) implements com.enderio.core.common.transfer.IItemHandler {
        @Override
        public int getSlots() {
            return master.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return master.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return master.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return master.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return master.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return master.isItemValid(slot, stack);
        }
    }

    /**
     * A two-tank fluid handler where only the first tank is used, to exercise index handling.
     */
    private static class SimpleTank implements IFluidHandler, StateSnapshotter<FluidStack> {
        private final int capacity;
        private FluidStack fluid = FluidStack.EMPTY;

        SimpleTank(int capacity) {
            this.capacity = capacity;
        }

        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? fluid : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? capacity : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, resource)) {
                return 0;
            }

            int filled = Math.min(capacity - fluid.getAmount(), resource.getAmount());
            if (action.execute() && filled > 0) {
                fluid = resource.copyWithAmount(fluid.getAmount() + filled);
            }

            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (fluid.isEmpty() || !FluidStack.isSameFluidSameComponents(fluid, resource)) {
                return FluidStack.EMPTY;
            }

            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            int drained = Math.min(fluid.getAmount(), maxDrain);
            if (drained <= 0) {
                return FluidStack.EMPTY;
            }

            FluidStack result = fluid.copyWithAmount(drained);
            if (action.execute()) {
                int remaining = fluid.getAmount() - drained;
                fluid = remaining > 0 ? fluid.copyWithAmount(remaining) : FluidStack.EMPTY;
            }

            return result;
        }

        @Override
        public FluidStack createSnapshot() {
            return fluid.copy();
        }

        @Override
        public void revertToSnapshot(FluidStack snapshot) {
            fluid = snapshot;
        }
    }
}
