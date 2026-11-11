package com.enderio.core.shim.neoforged.neoforge.client.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Fabric shim of NeoForge's {@code ClientPacketDistributor}: sends play payloads to the server with
 * {@link ClientPlayNetworking#send}. Client only. Written for Ender IO against the public NeoForge API shape.
 */
public final class ClientPacketDistributor {
    private ClientPacketDistributor() {
    }

    public static void sendToServer(CustomPacketPayload payload, CustomPacketPayload... payloads) {
        ClientPlayNetworking.send(payload);
        for (CustomPacketPayload extra : payloads) {
            ClientPlayNetworking.send(extra);
        }
    }
}
