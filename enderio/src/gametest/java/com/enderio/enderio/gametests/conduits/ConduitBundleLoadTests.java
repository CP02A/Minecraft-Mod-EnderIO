package com.enderio.enderio.gametests.conduits;

import com.enderio.enderio.gametests.util.EnderAssertException;
import com.enderio.enderio.init.EIOConduits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Data loaded into a bundle that is already in the level ({@code /data merge}, schematic tools): conduits it removes
 * must leave their networks, conduits it adds must connect.
 */
@ForEachTest(groups = "conduit.load")
public class ConduitBundleLoadTests {

    private static void load(ConduitGameTestHelper helper, int x, int y, int z, CompoundTag tag) {
        var bundle = helper.getConduitBundle(x, y, z, false);
        bundle.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        bundle.setChanged();
    }

    private static CompoundTag save(ConduitGameTestHelper helper, int x, int y, int z) {
        return helper.getConduitBundle(x, y, z, false).saveWithFullMetadata(helper.getLevel().registryAccess());
    }

    @GameTest
    @TestHolder(description = "Loading data without a conduit into a live bundle removes that conduit's node from its network.")
    public static void loadRemovingConduitLeavesNetwork(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(3, 2, 3));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var item = helper.getConduit(EIOConduits.ITEM);
            var energy = helper.getConduit(EIOConduits.ENERGY);
            var itemOnly = new AtomicReference<CompoundTag>();

            helper.startSequence()
                .thenExecute(() -> helper.fillAir(0, 1, 0, 2, 2, 2))
                // A bundle with only an item conduit, away from the others: the data to load.
                .thenExecute(() -> helper.placeConduit(item, 2, 1, 2))
                .thenExecute(() -> itemOnly.set(save(helper, 2, 1, 2)))
                // A (item + energy) next to B (energy).
                .thenExecute(() -> helper.placeConduit(energy, 0, 1, 0))
                .thenExecute(() -> helper.getConduitBundle(0, 1, 0, false).addConduit(item, null, helper.getPlayer()))
                .thenExecute(() -> helper.placeConduit(energy, 0, 1, 1))
                .thenExecute(() -> helper.assertNetworksMatchBetween(energy, 0, 1, 0, 0, 1, 1))
                .thenExecute(() -> load(helper, 0, 1, 0, itemOnly.get()))
                .thenExecuteAfter(5, () -> {
                    var a = helper.getConduitBundle(0, 1, 0, false);
                    helper.assertTrue(!a.hasConduitStrict(energy), "energy conduit removed by the load");
                    helper.assertTrue(a.hasConduitStrict(item), "item conduit kept");
                    int nodes = helper.getConduitBundle(0, 1, 1, false).getConduitNode(energy).getNetwork().nodeCount();
                    if (nodes != 1) {
                        throw new EnderAssertException("Expected B's energy network to have 1 node, found " + nodes);
                    }
                })
                .thenSucceed();
        });
    }

    @GameTest
    @TestHolder(description = "Loading data with a new conduit into a live bundle connects that conduit.")
    public static void loadAddingConduitConnects(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(3, 2, 3));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var item = helper.getConduit(EIOConduits.ITEM);
            var energy = helper.getConduit(EIOConduits.ENERGY);
            var itemAndEnergy = new AtomicReference<CompoundTag>();

            helper.startSequence()
                .thenExecute(() -> helper.fillAir(0, 1, 0, 2, 2, 2))
                // A bundle with item + energy conduits, away from the others: the data to load.
                .thenExecute(() -> helper.placeConduit(item, 2, 1, 2))
                .thenExecute(() -> helper.getConduitBundle(2, 1, 2, false).addConduit(energy, null, helper.getPlayer()))
                .thenExecute(() -> itemAndEnergy.set(save(helper, 2, 1, 2)))
                // A (item) next to B (energy).
                .thenExecute(() -> helper.placeConduit(item, 0, 1, 0))
                .thenExecute(() -> helper.placeConduit(energy, 0, 1, 1))
                .thenExecute(() -> load(helper, 0, 1, 0, itemAndEnergy.get()))
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(helper.getConduitBundle(0, 1, 0, false).hasConduitStrict(energy),
                        "energy conduit added by the load");
                    helper.assertNetworksMatchBetween(energy, 0, 1, 0, 0, 1, 1);
                })
                .thenSucceed();
        });
    }
}
