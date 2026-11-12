package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.compat.cctweaked.EIOBundledRedstoneProvider;
import com.enderio.enderio.content.conduits.type.redstone.RedstoneConduitConnectionConfig;
import com.enderio.enderio.init.EIOConduits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * CC: Tweaked part of {@link IntegrationGameTests}; only loaded when CC: Tweaked is present.
 */
final class ComputerCraftTestSupport {
    private ComputerCraftTestSupport() {
    }

    /**
     * A redstone conduit reads a redstone block (west, extract on red, the default) and outputs on its east side
     * (insert on red) into a redstone lamp. CC: Tweaked must see Ender IO's provider and read the red channel bit on the
     * east side; the extract-only west side is no bundled output.
     */
    static void bundledRedstoneFromRedstoneConduit(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        assertProviderRegistered(helper);

        helper.setBlock(0, 1, 0, Blocks.REDSTONE_BLOCK);
        helper.setBlock(2, 1, 0, Blocks.REDSTONE_LAMP);
        var redstoneConduit = helper.getConduit(EIOConduits.REDSTONE);
        var conduitPos = helper.absolutePos(1, 1, 0);
        int red = 1 << DyeColor.RED.getId();

        helper.startSequence()
            .thenIdle(1)
            .thenExecute(() -> helper.placeConduit(redstoneConduit, 1, 1, 0))
            .thenExecute(() -> {
                var bundle = helper.getConduitBundle(1, 1, 0);
                for (Direction side : List.of(Direction.WEST, Direction.EAST)) {
                    if (!bundle.getConnectionStatus(redstoneConduit, side).isEndpoint()) {
                        throw helper.fail("Redstone conduit has no endpoint on " + side + ": "
                            + bundle.getConnectionStatus(redstoneConduit, side));
                    }
                }
                bundle.setConnectionConfig(redstoneConduit, Direction.EAST, RedstoneConduitConnectionConfig.DEFAULT
                    .withIsInsert(true).withInsertChannel(DyeColor.RED).withIsExtract(false));
            })
            .thenWaitUntil(() -> {
                int output = bundledOutput(helper, conduitPos, Direction.EAST);
                if (output != red) {
                    throw helper.fail("Bundled output on the conduit's east side is " + output + ", expected " + red
                        + " (red)");
                }
            })
            .thenExecute(() -> {
                int west = new EIOBundledRedstoneProvider().getBundledRedstoneOutput(helper.getLevel(), conduitPos,
                    Direction.WEST);
                if (west != -1) {
                    throw helper.fail("The extract-only west side reports bundled output " + west + ", expected -1");
                }
                int north = bundledOutput(helper, conduitPos, Direction.NORTH);
                if (north != 0) {
                    throw helper.fail("The unconnected north side reports bundled output " + north + ", expected 0");
                }
            })
            .thenSucceed();
    }

    /**
     * What a computer next to {@code pos} on {@code side} reads ({@code dan200.computercraft.impl.BundledRedstone
     * #getOutput}: every registered provider, 0 if none answers). {@code ComputerCraftAPI#getBundledRedstoneOutput}
     * only asks CC's own blocks, so it cannot be used here.
     */
    private static int bundledOutput(EnderTestHelper helper, BlockPos pos, Direction side) {
        try {
            var method = Class.forName("dan200.computercraft.impl.BundledRedstone")
                .getMethod("getOutput", Level.class, BlockPos.class, Direction.class);
            return (int) method.invoke(null, helper.getLevel(), pos, side);
        } catch (ReflectiveOperationException e) {
            throw helper.fail("Cannot call CC: Tweaked's BundledRedstone.getOutput: " + e);
        }
    }

    /** CC: Tweaked keeps its providers in a private list (dan200.computercraft.impl.BundledRedstone). */
    private static void assertProviderRegistered(EnderTestHelper helper) {
        List<?> providers;
        try {
            var field = Class.forName("dan200.computercraft.impl.BundledRedstone").getDeclaredField("providers");
            field.setAccessible(true);
            providers = (List<?>) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw helper.fail("Cannot read CC: Tweaked's bundled redstone providers: " + e);
        }
        if (providers.stream().noneMatch(EIOBundledRedstoneProvider.class::isInstance)) {
            throw helper.fail("EIOBundledRedstoneProvider is not registered with CC: Tweaked: " + providers);
        }
    }
}
