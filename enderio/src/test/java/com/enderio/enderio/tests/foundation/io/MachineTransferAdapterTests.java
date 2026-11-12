package com.enderio.enderio.tests.foundation.io;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters;
import com.enderio.core.common.transfer.TransferHelpers;
import com.enderio.enderio.api.io.IOMode;
import com.enderio.enderio.api.io.energy.EnergyIOMode;
import com.enderio.enderio.foundation.inventory.MachineInventory;
import com.enderio.enderio.foundation.inventory.MachineInventoryLayout;
import com.enderio.enderio.foundation.io.DumbIOConfigurable;
import com.enderio.enderio.foundation.io.IOConfig;
import com.enderio.enderio.foundation.io.energy.MachineEnergyStorage;
import com.enderio.enderio.foundation.io.fluid.MachineFluidHandler;
import com.enderio.enderio.foundation.io.fluid.MachineTankLayout;
import com.enderio.enderio.foundation.io.fluid.TankAccess;
import net.minecraft.core.Direction;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ender IO's machine handlers exposed through {@link NeoForgeTransferAdapters} the way machine block entities expose them
 * (a sided view per capability query, journaled on the machine's handler), and consumed again through the wrappers.
 */
public class MachineTransferAdapterTests {

    /**
     * Item and fluid stacks need bound data components, which are bound once a server has loaded its data.
     */
    @BeforeAll
    public static void startServer() {
        EphemeralTestServerProvider.grabServer();
    }

    private static DumbIOConfigurable io(IOMode mode) {
        return new DumbIOConfigurable(IOConfig.of(mode));
    }

    private static MachineEnergyStorage energyStorage(IOMode sideMode, int capacity) {
        return new MachineEnergyStorage(io(sideMode), EnergyIOMode.Both, () -> capacity, () -> capacity);
    }

    private static MachineFluidHandler fluidHandler(IOMode sideMode, int... capacities) {
        var layout = MachineTankLayout.builder();
        for (int capacity : capacities) {
            layout.tank(new TankAccess(), capacity);
        }

        return new MachineFluidHandler(io(sideMode), layout.build());
    }

    // region Energy

    @Test
    public void energyViewsOfDifferentSidesShareOneJournal() {
        var storage = energyStorage(IOMode.BOTH, 1000);
        storage.setEnergyStored(500);

        // Every capability query creates a new adapter over a new sided view.
        var north = NeoForgeTransferAdapters.exposeEnergy(storage.getForSide(Direction.NORTH), storage);
        var south = NeoForgeTransferAdapters.exposeEnergy(storage.getForSide(Direction.SOUTH), storage);
        assertNotNull(north);
        assertNotNull(south);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(300, north.insert(300, transaction));
            assertEquals(800, south.extract(800, transaction));
            assertEquals(200, north.insert(200, transaction));
            assertEquals(200, storage.getEnergyStored());
        }

        assertEquals(500, storage.getEnergyStored());
    }

    @Test
    public void energyNestedCommitIsUndoneByOuterAbort() {
        var storage = energyStorage(IOMode.BOTH, 1000);
        var handler = NeoForgeTransferAdapters.exposeEnergy(storage.getForSide(Direction.UP), storage);
        assertNotNull(handler);

        try (var outer = Transaction.openRoot()) {
            handler.insert(100, outer);
            try (var inner = Transaction.open(outer)) {
                handler.insert(250, inner);
                inner.commit();
            }

            try (var inner = Transaction.open(outer)) {
                handler.extract(50, inner);
                // Aborted: only this extraction is undone.
            }

            assertEquals(350, storage.getEnergyStored());
        }

        assertEquals(0, storage.getEnergyStored());
    }

    @Test
    public void energySideIoConfigIsRespected() {
        var pushOnly = energyStorage(IOMode.PUSH, 1000);
        pushOnly.setEnergyStored(400);
        var handler = NeoForgeTransferAdapters.exposeEnergy(pushOnly.getForSide(Direction.EAST), pushOnly);
        assertNotNull(handler);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(0, handler.insert(100, transaction));
            assertEquals(150, handler.extract(150, transaction));
            transaction.commit();
        }

        assertEquals(250, pushOnly.getEnergyStored());

        var disabled = energyStorage(IOMode.DISABLED, 1000);
        assertNull(NeoForgeTransferAdapters.exposeEnergy(disabled.getForSide(Direction.EAST), disabled));
    }

    @Test
    public void unwrapEnergyReturnsOurOwnView() {
        var storage = energyStorage(IOMode.BOTH, 1000);
        IEnergyStorage view = storage.getForSide(Direction.NORTH);
        var exposed = NeoForgeTransferAdapters.exposeEnergy(view, storage);

        assertTrue(NeoForgeTransferAdapters.unwrapEnergy(exposed) == view);
    }

    // endregion

    // region Journal ordering

    /**
     * Two machines changed in interleaved order across nested transactions: each must be restored to its own state at
     * the start of the aborted transaction, not to another machine's or another level's snapshot.
     */
    @Test
    public void interleavedChangesToTwoMachinesRollBackPerLevel() {
        var first = energyStorage(IOMode.BOTH, 1000);
        var second = energyStorage(IOMode.BOTH, 1000);
        var a = NeoForgeTransferAdapters.exposeEnergy(first.getForSide(Direction.NORTH), first);
        var b = NeoForgeTransferAdapters.exposeEnergy(second.getForSide(Direction.NORTH), second);
        assertNotNull(a);
        assertNotNull(b);

        try (var outer = Transaction.openRoot()) {
            a.insert(100, outer);

            try (var middle = Transaction.open(outer)) {
                b.insert(200, middle);
                a.insert(10, middle);

                try (var inner = Transaction.open(middle)) {
                    a.insert(1, inner);
                    b.insert(2, inner);
                    inner.commit();
                }

                assertEquals(111, first.getEnergyStored());
                assertEquals(202, second.getEnergyStored());
                // middle aborts: inner's committed changes go with it.
            }

            assertEquals(100, first.getEnergyStored());
            assertEquals(0, second.getEnergyStored());

            b.insert(5, outer);
            outer.commit();
        }

        assertEquals(100, first.getEnergyStored());
        assertEquals(5, second.getEnergyStored());
    }

    @Test
    public void wrappedExecuteInsideAbortedTransactionIsRolledBack() {
        var storage = energyStorage(IOMode.BOTH, 1000);
        // What a consumer of the capability sees: our own adapter, wrapped back into Ender IO's interface.
        IEnergyStorage consumer = NeoForgeTransferAdapters.wrapEnergy(NeoForgeTransferAdapters.exposeEnergy(storage.getForSide(Direction.DOWN), storage));
        assertNotNull(consumer);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(400, consumer.receiveEnergy(400, false));
            assertEquals(400, storage.getEnergyStored());
        }

        assertEquals(0, storage.getEnergyStored());

        // Outside of a transaction an execute is final.
        assertEquals(400, consumer.receiveEnergy(400, false));
        assertEquals(400, storage.getEnergyStored());
    }

    // endregion

    // region Items

    @Test
    public void machineInventoryRollsBackThroughSidedViews() {
        var inventory = new MachineInventory(io(IOMode.BOTH), MachineInventoryLayout.builder().inputSlot().outputSlot().build());
        inventory.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 10));

        var north = NeoForgeTransferAdapters.exposeItems(inventory.getForSide(Direction.NORTH), inventory);
        var west = NeoForgeTransferAdapters.exposeItems(inventory.getForSide(Direction.WEST), inventory);
        assertNotNull(north);
        assertNotNull(west);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(16, north.insert(0, ItemResource.of(Items.IRON_ORE), 16, transaction));
            assertEquals(4, west.extract(1, ItemResource.of(Items.IRON_INGOT), 4, transaction));
            // The layout decides which slots accept insertion / allow extraction.
            assertEquals(0, west.insert(1, ItemResource.of(Items.IRON_INGOT), 1, transaction));
            assertEquals(0, west.extract(0, ItemResource.of(Items.IRON_ORE), 1, transaction));
        }

        assertTrue(inventory.getStackInSlot(0).isEmpty());
        assertEquals(10, inventory.getStackInSlot(1).getCount());
    }

    @Test
    public void machineInventoryRespectsSideConfig() {
        var inventory = new MachineInventory(io(IOMode.PULL), MachineInventoryLayout.builder().inputSlot().outputSlot().build());
        inventory.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 10));
        var handler = NeoForgeTransferAdapters.exposeItems(inventory.getForSide(Direction.UP), inventory);
        assertNotNull(handler);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(5, handler.insert(0, ItemResource.of(Items.IRON_ORE), 5, transaction));
            assertEquals(0, handler.extract(1, ItemResource.of(Items.IRON_INGOT), 5, transaction));
            transaction.commit();
        }

        assertEquals(5, inventory.getStackInSlot(0).getCount());
        assertEquals(10, inventory.getStackInSlot(1).getCount());

        var disabled = new MachineInventory(io(IOMode.DISABLED), MachineInventoryLayout.builder().inputSlot().build());
        assertNull(NeoForgeTransferAdapters.exposeItems(disabled.getForSide(Direction.UP), disabled));
    }

    // endregion

    // region Fluids

    @Test
    public void machineFluidHandlerRollsBackInPlaceGrowth() {
        var handler = fluidHandler(IOMode.BOTH, 4000);
        handler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        var exposed = NeoForgeTransferAdapters.exposeFluids(handler.getForSide(Direction.NORTH), handler);
        assertNotNull(exposed);

        // Filling a non-empty tank grows the stored stack in place; the snapshot must not share it.
        try (var transaction = Transaction.openRoot()) {
            assertEquals(500, exposed.insert(FluidResource.of(Fluids.WATER), 500, transaction));
            assertEquals(1500, handler.getFluidInTank(0).getAmount());
            assertEquals(1500, exposed.extract(FluidResource.of(Fluids.WATER), 2000, transaction));
            assertTrue(handler.getFluidInTank(0).isEmpty());
        }

        assertEquals(1000, handler.getFluidInTank(0).getAmount());
        assertTrue(handler.getFluidInTank(0).is(Fluids.WATER));
    }

    @Test
    public void machineFluidHandlerRejectsOtherFluidAndRespectsSideConfig() {
        var handler = fluidHandler(IOMode.PUSH, 4000);
        handler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        var exposed = NeoForgeTransferAdapters.exposeFluids(handler.getForSide(Direction.SOUTH), handler);
        assertNotNull(exposed);

        try (var transaction = Transaction.openRoot()) {
            // Push only: no input from this side.
            assertEquals(0, exposed.insert(FluidResource.of(Fluids.WATER), 100, transaction));
            assertEquals(0, exposed.extract(FluidResource.of(Fluids.LAVA), 100, transaction));
            assertEquals(100, exposed.extract(FluidResource.of(Fluids.WATER), 100, transaction));
            transaction.commit();
        }

        assertEquals(900, handler.getFluidInTank(0).getAmount());
    }

    // endregion

    // region TransferHelpers

    @Test
    public void insertItemFillsSlotsInOrder() {
        var inventory = new MachineInventory(io(IOMode.BOTH), MachineInventoryLayout.builder().inputSlot(3).build());
        inventory.setStackInSlot(0, new ItemStack(Items.DIAMOND, 60));
        inventory.setStackInSlot(1, new ItemStack(Items.EMERALD, 1));
        IItemHandler view = inventory.getForSide(null);

        ItemStack remainder = TransferHelpers.insertItem(view, new ItemStack(Items.DIAMOND, 70), true);
        assertEquals(2, remainder.getCount());
        assertEquals(60, inventory.getStackInSlot(0).getCount());
        assertTrue(inventory.getStackInSlot(2).isEmpty());

        remainder = TransferHelpers.insertItem(view, new ItemStack(Items.DIAMOND, 70), false);
        assertEquals(2, remainder.getCount());
        assertEquals(64, inventory.getStackInSlot(0).getCount());
        assertEquals(1, inventory.getStackInSlot(1).getCount());
        assertEquals(64, inventory.getStackInSlot(2).getCount());

        assertTrue(TransferHelpers.insertItem(view, ItemStack.EMPTY, false).isEmpty());
    }

    @Test
    public void tryFluidTransferMovesWhatFits() {
        var source = fluidHandler(IOMode.BOTH, 4000);
        var destination = fluidHandler(IOMode.BOTH, 1500);
        source.fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE);
        destination.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);

        FluidStack simulated = TransferHelpers.tryFluidTransfer(destination, source, 2000, false);
        assertEquals(1000, simulated.getAmount());
        assertEquals(3000, source.getFluidInTank(0).getAmount());
        assertEquals(500, destination.getFluidInTank(0).getAmount());

        FluidStack moved = TransferHelpers.tryFluidTransfer(destination, source, new FluidStack(Fluids.WATER, 2000), true);
        assertEquals(1000, moved.getAmount());
        assertTrue(moved.is(Fluids.WATER));
        assertEquals(2000, source.getFluidInTank(0).getAmount());
        assertEquals(1500, destination.getFluidInTank(0).getAmount());

        // Full destination, wrong fluid requested.
        assertTrue(TransferHelpers.tryFluidTransfer(destination, source, 100, true).isEmpty());
        assertTrue(TransferHelpers.tryFluidTransfer(fluidHandler(IOMode.BOTH, 1000), source, new FluidStack(Fluids.LAVA, 100), true).isEmpty());
        assertEquals(2000, source.getFluidInTank(0).getAmount());
    }

    @Test
    public void tryFluidTransferDoesNotMixFluids() {
        var source = fluidHandler(IOMode.BOTH, 4000);
        var destination = fluidHandler(IOMode.BOTH, 4000);
        source.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        destination.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);

        assertTrue(TransferHelpers.tryFluidTransfer(destination, source, 1000, true).isEmpty());
        assertEquals(1000, source.getFluidInTank(0).getAmount());
        assertEquals(1000, destination.getFluidInTank(0).getAmount());
    }

    @Test
    public void tryFluidTransferBetweenWrappedHandlersRollsBackWithTransaction() {
        var source = fluidHandler(IOMode.BOTH, 4000);
        var destination = fluidHandler(IOMode.BOTH, 4000);
        source.fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE);

        // Both ends seen through the loader API, e.g. a conduit moving fluid between two machines.
        IFluidHandler wrappedSource = NeoForgeTransferAdapters.wrapFluids(NeoForgeTransferAdapters.exposeFluids(source.getForSide(Direction.EAST), source));
        IFluidHandler wrappedDestination = NeoForgeTransferAdapters.wrapFluids(NeoForgeTransferAdapters.exposeFluids(destination.getForSide(Direction.WEST), destination));
        assertNotNull(wrappedSource);
        assertNotNull(wrappedDestination);

        try (var transaction = Transaction.openRoot()) {
            assertEquals(1000, TransferHelpers.tryFluidTransfer(wrappedDestination, wrappedSource, 1000, true).getAmount());
            assertEquals(2000, source.getFluidInTank(0).getAmount());
            assertEquals(1000, destination.getFluidInTank(0).getAmount());
        }

        assertEquals(3000, source.getFluidInTank(0).getAmount());
        assertTrue(destination.getFluidInTank(0).isEmpty());

        assertEquals(1000, TransferHelpers.tryFluidTransfer(wrappedDestination, wrappedSource, 1000, true).getAmount());
        assertEquals(2000, source.getFluidInTank(0).getAmount());
        assertEquals(1000, destination.getFluidInTank(0).getAmount());
    }

    // endregion
}
