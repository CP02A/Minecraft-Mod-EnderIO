package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.api.io.IOMode;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduit;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduitConnectionConfig;
import com.enderio.enderio.content.conduits.type.item.ItemConduitConnectionConfig;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * Ported from Ender IO's {@code ItemConduitTests#itemConduitBasicTransfer} and
 * {@code EnergyConduitTests#energyConduitBasicTransfer}. The item test moves items between two vanilla chests, so it
 * also covers Ender IO using Fabric Transfer API storages it did not expose (the "other mod" direction of rule 6).
 */
public class ConduitGameTests {

    @GameTest(maxTicks = 200)
    public void itemConduitTransfersBetweenChests(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, Blocks.CHEST);
        helper.setBlock(0, 1, 2, Blocks.CHEST);
        var itemConduit = helper.getConduit(EIOConduits.ITEM);
        int tickRate = itemConduit.value().type().getTickRate(itemConduit);

        helper.startSequence()
            .thenExecute(() -> helper.placeConduit(itemConduit, 0, 1, 1))
            .thenExecute(() -> helper.getConduitBundle(0, 1, 1).setConnectionConfig(itemConduit, Direction.NORTH,
                ItemConduitConnectionConfig.DEFAULT.withIsExtract(true).withIsInsert(false)
                    .withExtractRedstoneControl(RedstoneControl.NEVER_ACTIVE)))
            .thenExecute(() -> helper.getConduitBundle(0, 1, 1).setConnectionConfig(itemConduit, Direction.SOUTH,
                ItemConduitConnectionConfig.DEFAULT.withIsExtract(false).withIsInsert(true)))
            .thenExecute(() -> helper.insertIntoContainer(0, 1, 0, Items.DIRT, 1))
            // Redstone control "never": the item stays.
            .thenExecuteAfter(tickRate, () -> helper.assertContainerHasExactly(0, 1, 0, Items.DIRT, 1))
            .thenExecute(() -> helper.getConduitBundle(0, 1, 1).setConnectionConfig(itemConduit, Direction.NORTH,
                ItemConduitConnectionConfig.DEFAULT.withIsExtract(true).withIsInsert(false)
                    .withExtractRedstoneControl(RedstoneControl.ALWAYS_ACTIVE)))
            .thenExecuteAfter(tickRate, () -> helper.assertContainerHasExactly(0, 1, 2, Items.DIRT, 1))
            .thenExecuteAfter(tickRate, () -> helper.assertContainerHasExactly(0, 1, 0, Items.DIRT, 0))
            .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void energyConduitTransfersBetweenCapacitorBanks(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get());
        helper.setBlock(2, 1, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get());
        var energyConduit = helper.getConduit(EIOConduits.ENERGY);
        int transferRate = ((EnergyConduit) energyConduit.value()).transferRatePerTick();

        helper.startSequence()
            .thenIdle(1)
            .thenExecute(() -> helper.placeConduit(energyConduit, 1, 1, 0))
            .thenExecute(() -> helper.getConduitBundle(1, 1, 0).setConnectionConfig(energyConduit, Direction.WEST,
                EnergyConduitConnectionConfig.DEFAULT.withIsExtract(true).withIsInsert(false)
                    .withExtractRedstoneControl(RedstoneControl.ALWAYS_ACTIVE)))
            .thenExecute(() -> helper.getConduitBundle(1, 1, 0).setConnectionConfig(energyConduit, Direction.EAST,
                EnergyConduitConnectionConfig.DEFAULT.withIsExtract(false).withIsInsert(true)))
            .thenExecute(() -> helper.changeIoConfig(0, 1, 0, config -> config.setIOMode(Direction.EAST, IOMode.PUSH)))
            .thenExecute(() -> helper.provideEnergyExact(0, 1, 0, transferRate * 2))
            .thenExecuteAfter(10, () -> {
                int sink = helper.getEnergyStored(2, 1, 0);
                if (sink <= 0) {
                    throw helper.fail("Expected energy in the sink bank, found " + sink + " (source has "
                        + helper.getEnergyStored(0, 1, 0) + ")");
                }
            })
            .thenSucceed();
    }
}
