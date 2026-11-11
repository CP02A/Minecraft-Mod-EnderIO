package com.enderio.enderio.gametests.machines;

import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

@ForEachTest(groups = "machines.stirling_generator")
public class StirlingGeneratorTests {

    @GameTest
    @TestHolder(description = "The Stirling Generator burns solid fuel and generates energy when a capacitor is installed.")
    public static void stirlingGeneratorBurnsFuel(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.STIRLING_GENERATOR.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                helper.insertIntoContainer(0, 1, 0, EIOItems.BASIC_CAPACITOR.get(), 1);
                helper.insertIntoContainer(0, 1, 0, Items.COAL, 2);
            })
            // One piece of coal is taken as soon as the generator starts burning.
            .thenExecuteAfter(5, () -> helper.assertContainerHasExactly(0, 1, 0, Items.COAL, 1))
            .thenExecuteAfter(40, () -> helper.assertEnergyStoredAtLeast(0, 1, 0, 1))
            .thenSucceed());
    }

    @GameTest
    @TestHolder(description = "The Stirling Generator does not burn fuel without a capacitor.")
    public static void stirlingGeneratorNeedsCapacitor(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.STIRLING_GENERATOR.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> helper.insertIntoContainer(0, 1, 0, Items.COAL, 1))
            .thenExecuteAfter(40, () -> {
                helper.assertContainerHasExactly(0, 1, 0, Items.COAL, 1);
                helper.assertEnergyStored(0, 1, 0, 0);
            })
            .thenSucceed());
    }

    @GameTest
    @TestHolder(description = "A running Stirling Generator pushes its energy into an adjacent capacitor bank.")
    public static void stirlingGeneratorChargesCapacitorBank(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(2, 1, 1)
            .set(0, 0, 0, EIOBlocks.STIRLING_GENERATOR.get().defaultBlockState())
            .set(1, 0, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                helper.insertIntoContainer(0, 1, 0, EIOItems.BASIC_CAPACITOR.get(), 1);
                helper.insertIntoContainer(0, 1, 0, Items.COAL, 4);
            })
            .thenExecuteAfter(100, () -> helper.assertEnergyStoredAtLeast(1, 1, 0, 1))
            .thenSucceed());
    }
}
