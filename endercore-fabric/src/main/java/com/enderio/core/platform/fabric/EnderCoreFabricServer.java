package com.enderio.core.platform.fabric;

import net.fabricmc.api.DedicatedServerModInitializer;

/**
 * endercore's dedicated server entry point: runs after every mod's {@code main} entry point, so the shared common
 * setup tasks run here on a dedicated server.
 */
public final class EnderCoreFabricServer implements DedicatedServerModInitializer {
    @Override
    public void onInitializeServer() {
        EnderCoreFabric.afterAllMainEntryPoints();
    }
}
