package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.api.conduits.connection.ConnectionStatus;
import com.enderio.enderio.api.io.IOMode;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * A neighbour that changes what it exposes without a block update (an IO config change only calls
 * {@code Services.LOOKUPS.invalidate}) must still reach a conduit through its lookup cache's invalidation listener.
 */
public class LookupInvalidationGameTests {

    @GameTest(maxTicks = 100)
    public void conduitSeesIoConfigChangeWithoutBlockUpdate(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(0, 1, 0, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get());
        var energyConduit = helper.getConduit(EIOConduits.ENERGY);

        helper.startSequence()
            .thenIdle(1)
            .thenExecute(() -> helper.changeIoConfig(0, 1, 0, config -> config.setIOMode(Direction.EAST, IOMode.DISABLED)))
            .thenExecute(() -> helper.placeConduit(energyConduit, 1, 1, 0))
            .thenExecuteAfter(5, () -> helper.vanilla().assertValueEqual(
                helper.getConduitBundle(1, 1, 0).getConnectionStatus(energyConduit, Direction.WEST),
                ConnectionStatus.DISCONNECTED, "connection to a disabled side"))
            .thenExecute(() -> helper.changeIoConfig(0, 1, 0, config -> config.setIOMode(Direction.EAST, IOMode.NONE)))
            .thenExecuteAfter(5, () -> helper.vanilla().assertValueEqual(
                helper.getConduitBundle(1, 1, 0).getConnectionStatus(energyConduit, Direction.WEST),
                ConnectionStatus.CONNECTED_BLOCK, "connection after the side was enabled"))
            .thenSucceed();
    }
}
