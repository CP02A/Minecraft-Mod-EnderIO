package com.enderio.enderio.gametests.transfer;

import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

/**
 * Tests for the bridge between Ender IO's simulate/execute transfer interfaces and the loader's transfer API
 * ({@link NeoForgeTransferAdapters}), in both directions.
 * <ul>
 *     <li><b>Loader → Ender IO:</b> another mod talks to an Ender IO block through the loader capability; transactions
 *     must commit and roll back correctly.</li>
 *     <li><b>Ender IO → loader:</b> Ender IO code wraps a block of another mod (here: vanilla blocks exposed by the
 *     loader) and simulate must not change it, execute must.</li>
 * </ul>
 * The Fabric port must get the same tests against the Fabric Transfer API and Team Reborn Energy (isolation rule 6),
 * see {@code docs/testing.md}.
 */
@ForEachTest(groups = "transfer.bridge")
public class TransferBridgeTests {

    private static final BlockPos POS = new BlockPos(0, 1, 0);

    // region Loader -> Ender IO

    @GameTest
    @TestHolder(description = "Fluid inserted into an Ender IO tank through the loader API rolls back with the transaction and sticks on commit.")
    public static void loaderFluidIntoTankHonoursTransactions(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.FLUID_TANK.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                var handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(POS), null);
                helper.assertNotNull(handler, "fluid handler on the tank");

                try (var tx = Transaction.openRoot()) {
                    int inserted = handler.insert(FluidResource.of(Fluids.WATER), 1000, tx);
                    helper.assertValueEqual(inserted, 1000, "simulated insert amount");
                    // No commit: closing rolls back.
                }

                helper.assertContainerHasExactly(0, 1, 0, Fluids.WATER, 0);

                try (var tx = Transaction.openRoot()) {
                    handler.insert(FluidResource.of(Fluids.WATER), 1000, tx);
                    tx.commit();
                }

                helper.assertContainerHasExactly(0, 1, 0, Fluids.WATER, 1000);
            })
            .thenSucceed());
    }

    @GameTest
    @TestHolder(description = "Energy inserted into a capacitor bank through the loader API rolls back with the transaction and sticks on commit.")
    public static void loaderEnergyIntoCapacitorBankHonoursTransactions(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                var handler = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(POS), null);
                helper.assertNotNull(handler, "energy handler on the capacitor bank");

                try (var tx = Transaction.openRoot()) {
                    helper.assertTrue(handler.insert(500, tx) > 0, "capacitor bank accepts energy");
                }

                helper.assertEnergyStored(0, 1, 0, 0);

                int inserted;
                try (var tx = Transaction.openRoot()) {
                    inserted = handler.insert(500, tx);
                    tx.commit();
                }

                helper.assertEnergyStored(0, 1, 0, inserted);
            })
            .thenSucceed());
    }

    @GameTest
    @TestHolder(description = "Items inserted into an Ender IO machine through the loader API roll back with the transaction and stick on commit.")
    public static void loaderItemsIntoMachineHonoursTransactions(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.ALLOY_SMELTER.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                var handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(POS), null);
                helper.assertNotNull(handler, "item handler on the alloy smelter");

                try (var tx = Transaction.openRoot()) {
                    helper.assertValueEqual(handler.insert(ItemResource.of(Items.IRON_INGOT), 4, tx), 4, "simulated insert amount");
                }

                helper.assertContainerHasExactly(0, 1, 0, Items.IRON_INGOT, 0);

                try (var tx = Transaction.openRoot()) {
                    handler.insert(ItemResource.of(Items.IRON_INGOT), 4, tx);
                    tx.commit();
                }

                helper.assertContainerHasExactly(0, 1, 0, Items.IRON_INGOT, 4);
            })
            .thenSucceed());
    }

    // endregion

    // region Ender IO -> loader

    @GameTest
    @TestHolder(description = "Ender IO's item view of a foreign container only changes it on execute, not on simulate.")
    public static void enderIOItemsIntoForeignChest(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, Blocks.CHEST.defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                var view = NeoForgeTransferAdapters.wrapItems(helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(POS), null));
                helper.assertNotNull(view, "wrapped chest handler");

                var remainder = view.insertItem(0, new ItemStack(Items.DIAMOND, 3), true);
                helper.assertTrue(remainder.isEmpty(), "simulated insert accepted everything");
                helper.assertContainerHasExactly(0, 1, 0, Items.DIAMOND, 0);

                view.insertItem(0, new ItemStack(Items.DIAMOND, 3), false);
                helper.assertContainerHasExactly(0, 1, 0, Items.DIAMOND, 3);

                var extracted = view.extractItem(0, 2, true);
                helper.assertValueEqual(extracted.getCount(), 2, "simulated extract amount");
                helper.assertContainerHasExactly(0, 1, 0, Items.DIAMOND, 3);

                view.extractItem(0, 2, false);
                helper.assertContainerHasExactly(0, 1, 0, Items.DIAMOND, 1);
            })
            .thenSucceed());
    }

    @GameTest
    @TestHolder(description = "Ender IO's fluid view of a foreign block (vanilla cauldron) only changes it on execute.")
    public static void enderIOFluidIntoForeignCauldron(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, Blocks.CAULDRON.defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                var view = NeoForgeTransferAdapters.wrapFluids(helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(POS), null));
                helper.assertNotNull(view, "wrapped cauldron handler");

                int simulated = view.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.SIMULATE);
                helper.assertValueEqual(simulated, 1000, "simulated fill amount");
                helper.assertBlockPresent(Blocks.CAULDRON, POS);

                view.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
                helper.assertBlockPresent(Blocks.WATER_CAULDRON, POS);
            })
            .thenSucceed());
    }

    @GameTest
    @TestHolder(description = "Ender IO's energy view of a loader energy handler only changes it on execute, not on simulate.")
    public static void enderIOEnergyViewSimulateExecute(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                var handler = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(POS), null);
                var view = NeoForgeTransferAdapters.wrapEnergy(handler);
                helper.assertNotNull(view, "wrapped energy handler");

                int simulated = view.receiveEnergy(1000, true);
                helper.assertTrue(simulated > 0, "simulated receive accepted energy");
                helper.assertEnergyStored(0, 1, 0, 0);

                int received = view.receiveEnergy(1000, false);
                helper.assertEnergyStored(0, 1, 0, received);
            })
            .thenSucceed());
    }

    // endregion
}
