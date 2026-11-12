package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.init.EIOBlocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;

/**
 * Ported from Ender IO's {@code CapacitorBankTests}: banks store energy and multiblock banks share it.
 */
public class CapacitorBankGameTests {
    private static Block basicBank() {
        return EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get();
    }

    @GameTest(maxTicks = 200)
    public void singleCapacitorBankCharges(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, basicBank());
        int capacity = CapacitorTier.BASIC.getStorageCapacity();

        helper.startSequence()
            .thenExecute(() -> helper.provideEnergy(0, 1, 0, capacity / 2))
            .thenExecuteAfter(20, () -> helper.assertEnergyStored(0, 1, 0, capacity / 2))
            .thenExecute(() -> helper.provideEnergy(0, 1, 0, capacity))
            .thenExecuteAfter(20, () -> helper.assertEnergyStored(0, 1, 0, capacity))
            .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void doubleCapacitorBankSharesEnergy(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, basicBank());
        helper.setBlock(0, 2, 0, basicBank());
        int capacity = CapacitorTier.BASIC.getStorageCapacity();

        helper.startSequence()
            .thenExecuteAfter(1, () -> helper.provideEnergy(0, 1, 0, capacity))
            .thenExecuteAfter(20, () -> {
                helper.assertEnergyStored(0, 1, 0, capacity);
                helper.assertEnergyStored(0, 2, 0, capacity);
            })
            .thenExecute(() -> helper.provideEnergy(0, 1, 0, CapacitorTier.VIBRANT.getStorageCapacity()))
            .thenExecuteAfter(20, () -> {
                helper.assertEnergyStored(0, 1, 0, 2 * capacity);
                helper.assertEnergyStored(0, 2, 0, 2 * capacity);
            })
            .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void removingABankKeepsTheEnergy(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, basicBank());
        helper.setBlock(0, 2, 0, basicBank());
        int capacity = CapacitorTier.BASIC.getStorageCapacity();

        helper.startSequence()
            .thenExecuteAfter(1, () -> helper.provideEnergy(0, 1, 0, capacity))
            .thenExecuteAfter(20, () -> helper.assertEnergyStored(0, 1, 0, capacity))
            .thenExecute(() -> helper.destroyBlock(0, 2, 0))
            .thenExecuteAfter(20, () -> helper.assertEnergyStored(0, 1, 0, capacity))
            .thenSucceed();
    }
}
