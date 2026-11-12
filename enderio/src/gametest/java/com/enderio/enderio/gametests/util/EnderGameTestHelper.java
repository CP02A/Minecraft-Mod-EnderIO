package com.enderio.enderio.gametests.util;

import com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters;
import com.enderio.enderio.api.io.IOConfigurable;
import com.enderio.enderio.foundation.io.energy.IMachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import com.enderio.core.common.transfer.IFluidHandler;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;

import java.util.function.Consumer;

public class EnderGameTestHelper extends ExtendedGameTestHelper {
    public EnderGameTestHelper(GameTestInfo info) {
        super(info);
    }

    // Coordinate convention. Up to 1.21 the test origin was the structure block one layer below the structure, so
    // relative y = 1 was the structure's bottom layer (template y = 0), and all tests are written that way. Since 26.x
    // the origin is the structure's own corner. Shift by one layer to keep the old convention.
    private static final BlockPos LEGACY_ORIGIN_OFFSET = new BlockPos(0, 1, 0);

    @Override
    public BlockPos absolutePos(BlockPos relativePos) {
        return super.absolutePos(relativePos.subtract(LEGACY_ORIGIN_OFFSET));
    }

    @Override
    public BlockPos relativePos(BlockPos absolutePos) {
        return super.relativePos(absolutePos).offset(LEGACY_ORIGIN_OFFSET);
    }

    @Override
    public Vec3 absoluteVec(Vec3 relativeVec) {
        return super.absoluteVec(relativeVec.subtract(0, 1, 0));
    }

    @Override
    public Vec3 relativeVec(Vec3 absoluteVec) {
        return super.relativeVec(absoluteVec).add(0, 1, 0);
    }

    public void changeIoConfig(int x, int y, int z, Consumer<IOConfigurable> configurer) {
        var blockEntity = getLevel().getBlockEntity(absolutePos(new BlockPos(x, y, z)));
        if (blockEntity instanceof IOConfigurable ioConfigurable) {
            configurer.accept(ioConfigurable);
        } else {
            throw new EnderAssertException("No IOConfigurable at " + x + "," + y + "," + z);
        }
    }

    // region Item Storage

    public void insertIntoContainer(int x, int y, int z, Item item, int count) {
        insertIntoContainer(x, y, z, new ItemStack(item, count));
    }

    public void insertIntoContainer(int x, int y, int z, ItemStack itemStack) {
        var itemHandler = NeoForgeTransferAdapters.wrapItems(getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(new BlockPos(x, y, z)),
            null));
        if (itemHandler == null) {
            throw new EnderAssertException("No item handler at " + x + "," + y + "," + z);
        }

        int count = itemStack.getCount();
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            int toInsert = Math.min(count, itemHandler.getSlotLimit(i));
            var stackToInsert = itemStack.copyWithCount(toInsert);
            var remainder = itemHandler.insertItem(i, stackToInsert, false);
            count -= toInsert - remainder.getCount();
            if (count <= 0) {
                return;
            }
        }

        if (count > 0) {
            throw new EnderAssertException(
                "Could not insert " + itemStack.getCount() + " " + itemStack.getItem() + " into container at " + x + "," + y + "," + z);
        }
    }

    public void assertContainerHasExactly(int x, int y, int z, Item item, int count) {
        var itemHandler = NeoForgeTransferAdapters.wrapItems(getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(new BlockPos(x, y, z)),
            null));
        if (itemHandler == null) {
            throw new EnderAssertException("No item handler at " + x + "," + y + "," + z);
        }

        int foundCount = 0;
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            var stack = itemHandler.getStackInSlot(i);
            if (stack.is(item)) {
                foundCount += stack.getCount();
            }
        }

        if (foundCount != count) {
            throw new EnderAssertException("Expected " + count + " of " + item + " in container at " + x + "," + y
                + "," + z + " but found " + foundCount);
        }
    }

    public void assertContainerHasAtleast(int x, int y, int z, Item item, int count) {
        var itemHandler = NeoForgeTransferAdapters.wrapItems(getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(new BlockPos(x, y, z)),
            null));
        if (itemHandler == null) {
            throw new EnderAssertException("No item handler at " + x + "," + y + "," + z);
        }

        int foundCount = 0;
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            var stack = itemHandler.getStackInSlot(i);
            if (stack.is(item)) {
                foundCount += stack.getCount();
            }
        }

        if (foundCount < count) {
            throw new EnderAssertException("Expected " + count + " of " + item + " in container at " + x + "," + y
                + "," + z + " but found " + foundCount);
        }
    }

    /**
     * Insert an item into a specific slot of a container.
     */
    public void insertItemIntoSlot(int x, int y, int z, int slot, ItemStack itemStack) {
        var itemHandler = NeoForgeTransferAdapters.wrapItems(getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (itemHandler == null) {
            throw new EnderAssertException("No item handler at " + x + "," + y + "," + z);
        }

        var remainder = itemHandler.insertItem(slot, itemStack, false);
        if (!remainder.isEmpty()) {
            throw new EnderAssertException(
                "Could not insert " + itemStack.getCount() + " " + itemStack.getItem() + " into slot " + slot + " at " + x + "," + y + "," + z +
                    ", " + remainder.getCount() + " items remained");
        }
    }

    /**
     * Get the item stack in a specific slot of a container.
     */
    public ItemStack getItemInSlot(int x, int y, int z, int slot) {
        var itemHandler = NeoForgeTransferAdapters.wrapItems(getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (itemHandler == null) {
            throw new EnderAssertException("No item handler at " + x + "," + y + "," + z);
        }

        return itemHandler.getStackInSlot(slot);
    }

    /**
     * Assert that a specific slot contains a specific item.
     */
    public void assertSlotHasItem(int x, int y, int z, int slot, Item expectedItem) {
        ItemStack stack = getItemInSlot(x, y, z, slot);
        if (!stack.is(expectedItem)) {
            throw new EnderAssertException(
                "Expected " + expectedItem + " in slot " + slot + " at " + x + "," + y + "," + z +
                    ", but found: " + (stack.isEmpty() ? "empty" : stack.getItem()));
        }
    }

    /**
     * Assert that a specific slot is empty.
     */
    public void assertSlotHasNoItem(int x, int y, int z, int slot) {
        ItemStack stack = getItemInSlot(x, y, z, slot);
        if (!stack.isEmpty()) {
            throw new EnderAssertException(
                "Expected empty slot " + slot + " at " + x + "," + y + "," + z +
                    ", but found: " + stack.getItem());
        }
    }

    // endregion

    public void fillContainer(int x, int y, int z, FluidStack stack) {
        var fluidHandler = NeoForgeTransferAdapters.wrapFluids(getLevel().getCapability(Capabilities.Fluid.BLOCK, absolutePos(new BlockPos(x, y, z)),
            null));
        if (fluidHandler == null) {
            throw new EnderAssertException("No fluid handler at " + x + "," + y + "," + z);
        }

        int filled = fluidHandler.fill(stack, IFluidHandler.FluidAction.EXECUTE);

        if (filled < stack.getAmount()) {
            throw new EnderAssertException(
                "Could not fill tank with all " + stack.getAmount() + " of the fluid into container at " + x + "," + y + "," + z);
        }
    }

    public void fillContainer(int x, int y, int z, Fluid fluid, int amount) {
        fillContainer(x, y, z, new FluidStack(fluid, amount));
    }

    public long getAmountInHandler(int x, int y, int z, Fluid fluid) {
        var fluidHandler = NeoForgeTransferAdapters.wrapFluids(getLevel().getCapability(Capabilities.Fluid.BLOCK, absolutePos(new BlockPos(x, y, z)),
            null));
        if (fluidHandler == null) {
            throw new EnderAssertException("No fluid handler at " + x + "," + y + "," + z);
        }

        long totalAmount = 0;
        for (int i = 0; i < fluidHandler.getTanks(); i++) {
            if (fluidHandler.getFluidInTank(i).is(fluid)) {
                totalAmount += fluidHandler.getFluidInTank(i).getAmount();
            }
        }

        return totalAmount;
    }

    public void assertContainerHasExactly(int x, int y, int z, FluidStack stack) {
        var fluidHandler = NeoForgeTransferAdapters.wrapFluids(getLevel().getCapability(Capabilities.Fluid.BLOCK, absolutePos(new BlockPos(x, y, z)),
            null));
        if (fluidHandler == null) {
            throw new EnderAssertException("No fluid handler at " + x + "," + y + "," + z);
        }

        int foundAmount = fluidHandler.drain(stack.copyWithAmount(Integer.MAX_VALUE), IFluidHandler.FluidAction.SIMULATE).getAmount();

        if (foundAmount != stack.getAmount()) {
            throw new EnderAssertException("Expected " + stack.getAmount() + " of " + stack + " in tank at " + x + "," + y
                + "," + z + " but found " + foundAmount);
        }
    }

    public void assertContainerHasExactly(int x, int y, int z, Fluid fluid, int amount) {
        var fluidHandler = NeoForgeTransferAdapters.wrapFluids(getLevel().getCapability(Capabilities.Fluid.BLOCK, absolutePos(new BlockPos(x, y, z)),
            null));
        if (fluidHandler == null) {
            throw new EnderAssertException("No fluid handler at " + x + "," + y + "," + z);
        }

        int foundAmount = fluidHandler.drain(new FluidStack(fluid, Integer.MAX_VALUE), IFluidHandler.FluidAction.SIMULATE).getAmount();

        if (foundAmount != amount) {
            throw new EnderAssertException("Expected " + amount + " of " + fluid + " in tank at " + x + "," + y
                + "," + z + " but found " + foundAmount);
        }
    }

    /**
     * Provide energy to a block entity by directly accessing its energy capability.
     */
    public void provideEnergyExact(int x, int y, int z, int amount) {
        var energyHandler = NeoForgeTransferAdapters.wrapEnergy(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (energyHandler == null) {
            throw new EnderAssertException("No energy handler at " + x + "," + y + "," + z);
        }

        // Short path for MachineEnergyHandler to avoid insertion limits.
        if (energyHandler instanceof IMachineEnergyStorage machineEnergyStorage) {
            int inserted = machineEnergyStorage.addEnergy(amount);
            if (inserted != amount) {
                throw new EnderAssertException("Could not insert all " + amount + " energy into block at " + x + "," + y + "," + z + ", only inserted " + inserted);
            }

            return;
        }

        int inserted = energyHandler.receiveEnergy(amount, false);
        if (inserted != amount) {
            throw new EnderAssertException("Could not insert all " + amount + " energy into block at " + x + "," + y + "," + z + ", only inserted " + inserted);
        }
    }

    /**
     * Provide energy to a block entity by directly accessing its energy capability.
     */
    public void provideEnergy(int x, int y, int z, int amount) {
        var energyHandler = NeoForgeTransferAdapters.wrapEnergy(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (energyHandler == null) {
            throw new EnderAssertException("No energy handler at " + x + "," + y + "," + z);
        }

        // Short path for MachineEnergyHandler to avoid insertion limits.
        if (energyHandler instanceof IMachineEnergyStorage machineEnergyStorage) {
            machineEnergyStorage.addEnergy(amount);
            return;
        }

        energyHandler.receiveEnergy(amount, false);
    }

    /**
     * Assert that a block has exactly the expected amount of energy stored.
     */
    public void assertEnergyStored(int x, int y, int z, int expectedAmount) {
        var energyHandler = NeoForgeTransferAdapters.wrapEnergy(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (energyHandler == null) {
            throw new EnderAssertException("No energy handler at " + x + "," + y + "," + z);
        }

        int stored = energyHandler.getEnergyStored();
        if (stored != expectedAmount) {
            throw new EnderAssertException("Expected " + expectedAmount + " energy in block at " + x + "," + y + "," + z + ", but found " + stored);
        }
    }

    /**
     * Assert that a block has at least the expected minimum amount of energy stored.
     */
    public void assertEnergyStoredAtLeast(int x, int y, int z, int minAmount) {
        var energyHandler = NeoForgeTransferAdapters.wrapEnergy(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (energyHandler == null) {
            throw new EnderAssertException("No energy handler at " + x + "," + y + "," + z);
        }

        int stored = energyHandler.getEnergyStored();
        if (stored < minAmount) {
            throw new EnderAssertException("Expected at least " + minAmount + " energy in block at " + x + "," + y + "," + z + ", but found " + stored);
        }
    }

    /**
     * Assert that a block has at most the expected maximum amount of energy stored.
     */
    public void assertEnergyStoredAtMost(int x, int y, int z, int maxAmount) {
        var energyHandler = NeoForgeTransferAdapters.wrapEnergy(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (energyHandler == null) {
            throw new EnderAssertException("No energy handler at " + x + "," + y + "," + z);
        }

        int stored = energyHandler.getEnergyStored();
        if (stored > maxAmount) {
            throw new EnderAssertException("Expected at most " + maxAmount + " energy in block at " + x + "," + y + "," + z + ", but found " + stored);
        }
    }

    /**
     * Get the amount of energy stored in a block.
     */
    public int getEnergyStored(int x, int y, int z) {
        var energyHandler = NeoForgeTransferAdapters.wrapEnergy(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(new BlockPos(x, y, z)), null));
        if (energyHandler == null) {
            throw new EnderAssertException("No energy handler at " + x + "," + y + "," + z);
        }

        return energyHandler.getEnergyStored();
    }
}
