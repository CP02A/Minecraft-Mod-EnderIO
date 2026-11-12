package com.enderio.core.shim.neoforged.fml.util.thread;

import com.enderio.core.platform.Services;
import com.enderio.core.shim.neoforged.fml.LogicalSide;
import net.minecraft.server.MinecraftServer;

/**
 * Fabric shim of FML's {@code EffectiveSide}: the logical side of the current thread. On a dedicated server
 * everything is the server; on the physical client, the integrated server's thread is the server and every other
 * thread counts as the client (FML also treats its own server worker threads as server; this shim does not).
 */
public final class EffectiveSide {
    private EffectiveSide() {
    }

    public static LogicalSide get() {
        if (!Services.PLATFORM.isPhysicalClient()) {
            return LogicalSide.SERVER;
        }

        MinecraftServer server = Services.PLATFORM.currentServer();
        return server != null && server.isSameThread() ? LogicalSide.SERVER : LogicalSide.CLIENT;
    }
}
