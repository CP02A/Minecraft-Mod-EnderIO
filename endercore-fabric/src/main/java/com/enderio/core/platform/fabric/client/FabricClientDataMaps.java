package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.fabric.FabricPlatformDataMaps;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Applies synced data maps on the client. A client playing on its own integrated server shares the server's values
 * (same JVM), so it ignores the payload and keeps them on disconnect.
 */
final class FabricClientDataMaps {
    private FabricClientDataMaps() {
    }

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(FabricPlatformDataMaps.SyncPayload.TYPE, (payload, context) -> {
            if (context.client().hasSingleplayerServer()) {
                return;
            }

            var map = FabricPlatformDataMaps.get(payload.dataMap());
            if (map != null) {
                map.setSynced(payload.values());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
            if (!client.hasSingleplayerServer()) {
                FabricPlatformDataMaps.clearAll();
            }
        });
    }
}
