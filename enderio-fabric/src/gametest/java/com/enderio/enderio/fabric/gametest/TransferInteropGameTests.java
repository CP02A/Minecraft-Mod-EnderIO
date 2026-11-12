package com.enderio.enderio.fabric.gametest;

import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.platform.Services;
import com.enderio.enderio.api.io.IOMode;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import team.reborn.energy.api.EnergyStorage;

/**
 * Isolation rule 6 on real Ender IO machines: other mods reach them through the Fabric Transfer API (items, fluids)
 * and Team Reborn Energy, and Ender IO machines push into storages of other mods. Both directions, with commit and
 * rollback.
 */
public class TransferInteropGameTests {

    private static <T> T require(EnderTestHelper helper, T value, String what) {
        if (value == null) {
            throw helper.fail(what + " not found");
        }

        return value;
    }

    // region Energy (Team Reborn Energy)

    @GameTest(maxTicks = 200)
    public void teamRebornEnergyChargesCapacitorBank(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get());

        helper.startSequence()
            .thenIdle(1)
            .thenExecute(() -> {
                EnergyStorage storage = require(helper,
                    EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(0, 1, 0), Direction.UP), "TR energy");

                try (Transaction transaction = Transaction.openOuter()) {
                    long inserted = storage.insert(5_000, transaction);
                    vanilla.assertValueEqual(inserted > 0, true, "TR insert accepted (" + inserted + ")");
                    transaction.commit();
                }

                int afterCommit = helper.getEnergyStored(0, 1, 0);
                vanilla.assertValueEqual(afterCommit > 0, true, "Ender IO energy after commit (" + afterCommit + ")");
                vanilla.assertValueEqual((long) afterCommit, storage.getAmount(), "TR and Ender IO amounts");

                // Rollback: an aborted transaction leaves the bank unchanged.
                try (Transaction transaction = Transaction.openOuter()) {
                    storage.insert(1_000, transaction);
                    storage.extract(500, transaction);
                }

                helper.assertEnergyStored(0, 1, 0, afterCommit);

                try (Transaction transaction = Transaction.openOuter()) {
                    long extracted = storage.extract(1_000, transaction);
                    vanilla.assertValueEqual(extracted > 0, true, "TR extract (" + extracted + ")");
                    transaction.commit();
                    helper.assertEnergyStored(0, 1, 0, afterCommit - (int) extracted);
                }
            })
            .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void capacitorBankPushesIntoTeamRebornEnergyStorage(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get());
        helper.setBlock(1, 1, 0, EnderIOFabricGameTestMod.trSinkBlock);

        helper.startSequence()
            .thenIdle(1)
            .thenExecute(() -> {
                helper.changeIoConfig(0, 1, 0, config -> config.setIOMode(Direction.EAST, IOMode.PUSH));
                helper.provideEnergy(0, 1, 0, 10_000);
            })
            .thenExecuteAfter(10, () -> {
                var sink = (EnderIOFabricGameTestMod.TrSinkBlockEntity) helper.getLevel()
                    .getBlockEntity(helper.absolutePos(1, 1, 0));
                long received = require(helper, sink, "TR sink").storage.getAmount();
                vanilla.assertValueEqual(received > 0, true, "energy pushed into the TR storage (" + received + ")");
                helper.assertEnergyStored(0, 1, 0, 10_000 - (int) received);
            })
            .thenSucceed();
    }

    // endregion

    // region Items (Fabric Transfer API)

    @GameTest(maxTicks = 200)
    public void fabricTransferFeedsAndEmptiesAlloySmelter(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.ALLOY_SMELTER.get());

        helper.startSequence()
            .thenExecute(() -> {
                helper.insertIntoContainer(0, 1, 0, EIOItems.OCTADIC_CAPACITOR.get(), 1);
                helper.provideEnergyExact(0, 1, 0, 10_000);

                Storage<ItemVariant> storage = require(helper,
                    ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(0, 1, 0), Direction.UP), "item storage");

                // Aborted insert: nothing arrives.
                try (Transaction transaction = Transaction.openOuter()) {
                    storage.insert(ItemVariant.of(Items.IRON_INGOT), 1, transaction);
                }

                helper.assertContainerHasExactly(0, 1, 0, Items.IRON_INGOT, 0);

                try (Transaction transaction = Transaction.openOuter()) {
                    vanilla.assertValueEqual(storage.insert(ItemVariant.of(Items.IRON_INGOT), 1, transaction), 1L, "iron");
                    vanilla.assertValueEqual(storage.insert(ItemVariant.of(Items.COAL), 2, transaction), 2L, "coal");
                    vanilla.assertValueEqual(storage.insert(ItemVariant.of(Items.OBSIDIAN), 1, transaction), 1L, "obsidian");
                    transaction.commit();
                }
            })
            .thenExecuteAfter(20, () -> {
                Storage<ItemVariant> storage = require(helper,
                    ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(0, 1, 0), Direction.DOWN), "item storage");
                try (Transaction transaction = Transaction.openOuter()) {
                    long extracted = storage.extract(ItemVariant.of(EIOItems.DARK_STEEL_INGOT.get()), 2, transaction);
                    vanilla.assertValueEqual(extracted, 2L, "dark steel extracted through the Transfer API");
                    transaction.commit();
                }

                helper.assertContainerHasExactly(0, 1, 0, EIOItems.DARK_STEEL_INGOT.get(), 0);
            })
            .thenSucceed();
    }

    // endregion

    // region Fluids (Fabric Transfer API)

    @GameTest(maxTicks = 200)
    public void fabricTransferFillsAndDrainsFluidTank(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.FLUID_TANK.get());

        helper.startSequence()
            .thenExecute(() -> {
                Storage<FluidVariant> storage = require(helper,
                    FluidStorage.SIDED.find(helper.getLevel(), helper.absolutePos(0, 1, 0), Direction.UP), "fluid storage");
                IFluidHandler tank = require(helper,
                    Services.TRANSFER.findFluids(helper.getLevel(), helper.absolutePos(0, 1, 0), null), "Ender IO tank");

                try (Transaction transaction = Transaction.openOuter()) {
                    long inserted = storage.insert(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET * 2, transaction);
                    vanilla.assertValueEqual(inserted, FluidConstants.BUCKET * 2, "water inserted (droplets)");
                    transaction.commit();
                }

                vanilla.assertValueEqual(tank.getFluidInTank(0).getAmount(), 2000, "tank contents (mB)");

                try (Transaction transaction = Transaction.openOuter()) {
                    storage.extract(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET, transaction);
                }

                vanilla.assertValueEqual(tank.getFluidInTank(0).getAmount(), 2000, "tank contents after abort (mB)");

                try (Transaction transaction = Transaction.openOuter()) {
                    long extracted = storage.extract(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET, transaction);
                    vanilla.assertValueEqual(extracted, FluidConstants.BUCKET, "water extracted (droplets)");
                    transaction.commit();
                }

                vanilla.assertValueEqual(tank.getFluidInTank(0).getAmount(), 1000, "tank contents after extract (mB)");
            })
            .thenSucceed();
    }

    // endregion
}
