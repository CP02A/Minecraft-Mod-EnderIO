package com.enderio.core.fabric.gametest;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.fabric.gametest.EnderCoreGameTestMod.MachineBlockEntity;
import com.enderio.core.fabric.gametest.EnderCoreGameTestMod.TrBufferBlockEntity;
import com.enderio.core.platform.Services;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.enderio.core.shim.neoforged.neoforge.fluids.SimpleFluidContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluids;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * Isolation rule 6: the Fabric transfer bridges in both directions, with transaction commit and rollback.
 * <ul>
 *     <li>Fabric Transfer API / Team Reborn Energy -> endercore handlers exposed by the platform service;</li>
 *     <li>endercore {@code Services.TRANSFER} -> vanilla blocks exposed by Fabric API (chest, cauldron) and a plain
 *     TR Energy storage;</li>
 *     <li>item stacks: component-backed energy and fluid items, both ways.</li>
 * </ul>
 */
public class TransferBridgeGameTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static MachineBlockEntity placeMachine(GameTestHelper helper) {
        helper.setBlock(POS, EnderCoreGameTestMod.MACHINE_BLOCK.get());
        return helper.getBlockEntity(POS, MachineBlockEntity.class);
    }

    private static <T> T require(GameTestHelper helper, T value, String what) {
        if (value == null) {
            throw helper.assertionException(what + " not found");
        }

        return value;
    }

    // region Items

    @GameTest
    public void fabricItemsIntoEndercore(GameTestHelper helper) {
        MachineBlockEntity machine = placeMachine(helper);
        Storage<ItemVariant> storage = require(helper,
            ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(POS), Direction.UP), "item storage");

        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(storage.insert(ItemVariant.of(Items.DIAMOND), 10, transaction), 10L, "inserted");
            transaction.commit();
        }

        helper.assertValueEqual(machine.items.getStackInSlot(0).getCount(), 10, "endercore slot 0");

        // Aborted transactions roll the endercore inventory back.
        try (Transaction transaction = Transaction.openOuter()) {
            storage.insert(ItemVariant.of(Items.DIAMOND), 5, transaction);
            storage.extract(ItemVariant.of(Items.DIAMOND), 3, transaction);
        }

        helper.assertValueEqual(machine.items.getStackInSlot(0).getCount(), 10, "endercore slot 0 after abort");

        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(storage.extract(ItemVariant.of(Items.DIAMOND), 4, transaction), 4L, "extracted");
            transaction.commit();
        }

        helper.assertValueEqual(machine.items.getStackInSlot(0).getCount(), 6, "endercore slot 0 after extract");
        helper.succeed();
    }

    @GameTest
    public void endercoreItemsIntoFabricChest(GameTestHelper helper) {
        BlockPos chestPos = POS.east();
        helper.setBlock(chestPos, Blocks.CHEST);
        IItemHandler chest = require(helper,
            Services.TRANSFER.findItems(helper.getLevel(), helper.absolutePos(chestPos), Direction.UP), "chest handler");

        helper.assertValueEqual(chest.insertItem(0, new ItemStack(Items.IRON_INGOT, 16), true).getCount(), 0,
            "simulated remainder");
        helper.assertTrue(helper.<net.minecraft.world.level.block.entity.ChestBlockEntity>getBlockEntity(chestPos,
            net.minecraft.world.level.block.entity.ChestBlockEntity.class).isEmpty(), "chest empty after simulation");

        helper.assertValueEqual(chest.insertItem(0, new ItemStack(Items.IRON_INGOT, 16), false).getCount(), 0,
            "remainder");
        Container container = helper.getBlockEntity(chestPos, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        helper.assertValueEqual(container.getItem(0).getCount(), 16, "chest slot 0");

        helper.assertValueEqual(chest.extractItem(0, 5, false).getCount(), 5, "extracted");
        helper.assertValueEqual(container.getItem(0).getCount(), 11, "chest slot 0 after extract");
        helper.succeed();
    }

    // endregion

    // region Energy

    @GameTest
    public void trEnergyIntoEndercore(GameTestHelper helper) {
        MachineBlockEntity machine = placeMachine(helper);
        EnergyStorage tile = require(helper,
            EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH), "TR energy storage");
        SimpleEnergyStorage source = new SimpleEnergyStorage(1000, 1000, 1000);
        source.amount = 500;

        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(EnergyStorageUtil.move(source, tile, 300, transaction), 300L, "moved");
            transaction.commit();
        }

        helper.assertValueEqual(machine.energy.getEnergyStored(), 300, "endercore energy");
        helper.assertValueEqual(source.amount, 200L, "source energy");

        try (Transaction transaction = Transaction.openOuter()) {
            EnergyStorageUtil.move(source, tile, 100, transaction);
        }

        helper.assertValueEqual(machine.energy.getEnergyStored(), 300, "endercore energy after abort");
        helper.assertValueEqual(source.amount, 200L, "source energy after abort");
        helper.succeed();
    }

    @GameTest
    public void endercoreEnergyIntoTr(GameTestHelper helper) {
        BlockPos bufferPos = POS.east();
        helper.setBlock(bufferPos, EnderCoreGameTestMod.TR_BUFFER_BLOCK.get());
        TrBufferBlockEntity buffer = helper.getBlockEntity(bufferPos, TrBufferBlockEntity.class);
        IEnergyStorage energy = require(helper,
            Services.TRANSFER.findEnergy(helper.getLevel(), helper.absolutePos(bufferPos), Direction.WEST), "energy");

        helper.assertTrue(energy.canReceive() && energy.canExtract(), "TR buffer accepts and provides energy");
        helper.assertValueEqual(energy.receiveEnergy(400, true), 400, "simulated");
        helper.assertValueEqual(buffer.storage.amount, 0L, "TR energy after simulation");
        helper.assertValueEqual(energy.receiveEnergy(400, false), 400, "received");
        helper.assertValueEqual(buffer.storage.amount, 400L, "TR energy");
        helper.assertValueEqual(energy.extractEnergy(150, false), 150, "extracted");
        helper.assertValueEqual(energy.getEnergyStored(), 250, "TR energy after extract");
        helper.succeed();
    }

    @GameTest
    public void unwrapEnergyRecognisesEndercoreStorages(GameTestHelper helper) {
        MachineBlockEntity machine = placeMachine(helper);
        BlockPos bufferPos = POS.east();
        helper.setBlock(bufferPos, EnderCoreGameTestMod.TR_BUFFER_BLOCK.get());

        IEnergyStorage own = require(helper,
            Services.TRANSFER.findEnergy(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH), "machine energy");
        helper.assertTrue(Services.TRANSFER.unwrapEnergy(own) == machine.energy, "machine energy unwraps to its view");

        IEnergyStorage foreign = require(helper,
            Services.TRANSFER.findEnergy(helper.getLevel(), helper.absolutePos(bufferPos), Direction.WEST), "TR energy");
        helper.assertTrue(Services.TRANSFER.unwrapEnergy(foreign) == null, "TR storage does not unwrap");
        helper.succeed();
    }

    // endregion

    // region Fluids

    @GameTest
    public void fabricFluidsIntoEndercore(GameTestHelper helper) {
        MachineBlockEntity machine = placeMachine(helper);
        Storage<FluidVariant> storage = require(helper,
            FluidStorage.SIDED.find(helper.getLevel(), helper.absolutePos(POS), null), "fluid storage");

        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(storage.insert(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET, transaction),
                FluidConstants.BUCKET, "inserted droplets");
            transaction.commit();
        }

        helper.assertValueEqual(machine.tank.fluid().getAmount(), 1000, "endercore tank (mB)");

        // Partial millibuckets are not moved.
        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(storage.insert(FluidVariant.of(Fluids.WATER), 100, transaction), 81L,
                "inserted droplets (whole mB)");
        }

        helper.assertValueEqual(machine.tank.fluid().getAmount(), 1000, "endercore tank after abort");
        helper.succeed();
    }

    @GameTest
    public void endercoreFluidsFromCauldron(GameTestHelper helper) {
        BlockPos cauldronPos = POS.east();
        helper.setBlock(cauldronPos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        IFluidHandler cauldron = require(helper,
            Services.TRANSFER.findFluids(helper.getLevel(), helper.absolutePos(cauldronPos), Direction.UP), "cauldron");

        FluidStack drained = cauldron.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(drained.is(Fluids.WATER), "drained water");
        helper.assertValueEqual(drained.getAmount(), 1000, "drained mB");
        helper.assertBlockPresent(Blocks.CAULDRON, cauldronPos);
        helper.succeed();
    }

    // endregion

    // region Items with energy / fluids

    @GameTest
    public void itemEnergyBothWays(GameTestHelper helper) {
        ItemStack battery = EnderCoreGameTestMod.BATTERY.toStack();
        IEnergyStorage energy = require(helper, Services.TRANSFER.findEnergy(battery), "battery energy");
        helper.assertValueEqual(energy.receiveEnergy(250, false), 250, "received");
        helper.assertValueEqual(battery.get(EnderCoreGameTestMod.ENERGY.get()), 250, "component written to the stack");

        // The same item through Team Reborn Energy.
        ContainerItemContext context = ContainerItemContext.withConstant(battery);
        EnergyStorage tr = require(helper, context.find(EnergyStorage.ITEM), "TR item energy");
        helper.assertValueEqual(tr.getAmount(), 250L, "TR sees endercore energy");
        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(tr.extract(1000, transaction), 250L, "TR extracted");
        }

        helper.succeed();
    }

    @GameTest
    public void itemFluidsBothWays(GameTestHelper helper) {
        ItemStack canister = EnderCoreGameTestMod.CANISTER.toStack();
        IFluidHandlerItem fluids = require(helper, Services.TRANSFER.findFluids(canister), "canister fluids");
        helper.assertValueEqual(fluids.fill(new FluidStack(Fluids.LAVA, 1500), IFluidHandler.FluidAction.EXECUTE), 1500,
            "filled");
        SimpleFluidContent content = canister.get(EnderCoreGameTestMod.FLUID.get());
        helper.assertTrue(content != null && content.is(Fluids.LAVA) && content.getAmount() == 1500,
            "component written to the stack");

        // Strict tank: only water, and fills convert to the held fluid.
        ItemStack waterCanister = EnderCoreGameTestMod.WATER_CANISTER.toStack();
        IFluidHandlerItem water = require(helper, Services.TRANSFER.findFluids(waterCanister), "water canister");
        helper.assertValueEqual(water.fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.EXECUTE), 0,
            "lava rejected");
        helper.assertValueEqual(water.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE), 100,
            "water accepted");

        // A vanilla bucket through the Transfer API: the container changes, the original stack does not.
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        IFluidHandlerItem bucketFluids = require(helper, Services.TRANSFER.findFluids(bucket), "bucket fluids");
        helper.assertValueEqual(bucketFluids.drain(1000, IFluidHandler.FluidAction.EXECUTE).getAmount(), 1000, "drained");
        helper.assertTrue(bucketFluids.getContainer().is(Items.BUCKET), "container is now an empty bucket");
        helper.assertTrue(bucket.is(Items.WATER_BUCKET), "original stack unchanged");
        helper.succeed();
    }

    // endregion
}
