package com.enderio.core.common.network;

import com.enderio.core.common.network.menu.ClientboundSyncSlotDataPacket;
import com.enderio.core.common.network.menu.ServerboundSetSyncSlotDataPacket;
import com.enderio.core.platform.PayloadRegistrations;
import com.enderio.core.platform.Services;

/**
 * endercore's network payloads. Registered once from {@link com.enderio.core.EnderCore#init()}.
 */
public final class CoreNetwork {
    private static final String PROTOCOL_VERSION = "1.0";

    private CoreNetwork() {
    }

    public static void register() {
        Services.NETWORKING.register(PayloadRegistrations.create(PROTOCOL_VERSION)
            .toClient(EmitParticlePacket.TYPE, EmitParticlePacket.STREAM_CODEC,
                ClientPayloadHandler.getInstance()::handleEmitParticle)
            .toClient(EmitParticlesPacket.TYPE, EmitParticlesPacket.STREAM_CODEC,
                ClientPayloadHandler.getInstance()::handleEmitParticles)
            .toClient(ServerboundCDataSlotUpdate.TYPE, ServerboundCDataSlotUpdate.STREAM_CODEC,
                ClientPayloadHandler.getInstance()::handleDataSlotUpdate)
            .toServer(ClientboundDataSlotChange.TYPE, ClientboundDataSlotChange.STREAM_CODEC,
                ServerPayloadHandler.getInstance()::handleDataSlotChange)
            .toClient(ClientboundSyncSlotDataPacket.TYPE, ClientboundSyncSlotDataPacket.STREAM_CODEC,
                ClientPayloadHandler.getInstance()::handleSyncSlotDataPacket)
            .toServer(ServerboundSetSyncSlotDataPacket.TYPE, ServerboundSetSyncSlotDataPacket.STREAM_CODEC,
                ServerPayloadHandler.getInstance()::handleSetSyncSlotDataPacket));
    }
}
