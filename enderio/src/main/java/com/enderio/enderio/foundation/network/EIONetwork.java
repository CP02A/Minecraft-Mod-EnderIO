package com.enderio.enderio.foundation.network;

import com.enderio.core.platform.PayloadRegistrations;
import com.enderio.core.platform.Services;
import com.enderio.enderio.foundation.network.packets.ClientBoundRemoveCapacitorBankPacket;
import com.enderio.enderio.foundation.network.packets.ClientBoundSyncCapacitorBankPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundConduitExtraGuiDataPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundConduitListPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundFarmStationSoulPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundPoweredSpawnerSoulPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundSolarSoulPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundSoulEngineSoulPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundSyncTravelDataPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundTravelTargetRemovedPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundTravelTargetUpdatedPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundCountFilterPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundCycleIOConfigPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundDoubleChannelPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundEnderfaceInteractPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundOpenConduitFilterMenu;
import com.enderio.enderio.foundation.network.packets.ServerboundRequestShortTravelPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundRequestTravelPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundSetFluidFilterSlotPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundSetGhostSlotPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundSetItemFilterSlotPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundSyncProbeStatePacket;
import com.enderio.enderio.foundation.network.packets.ServerboundTimerFilterPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundToggleMagnetPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundTransferItemsPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundUpdateCoordinateSelectionNameMenuPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundUpdateCrafterTemplatePacket;
import com.enderio.enderio.foundation.network.packets.SetConduitConnectionConfigPacket;
import com.enderio.enderio.foundation.souldata.EngineSoul;
import com.enderio.enderio.foundation.souldata.FarmSoul;
import com.enderio.enderio.foundation.souldata.SolarSoul;
import com.enderio.enderio.foundation.souldata.SpawnerSoul;

/**
 * Registers Ender IO's payloads. Called once during mod construction ({@code EnderIO.init}).
 */
public class EIONetwork {
    private static final String PROTOCOL_VERSION = "3";

    public static void register() {
        // Sync soul data (optional)
        SpawnerSoul.SPAWNER.subscribeAsSyncable(ClientboundPoweredSpawnerSoulPacket::new);
        EngineSoul.ENGINE.subscribeAsSyncable(ClientboundSoulEngineSoulPacket::new);
        FarmSoul.FARM.subscribeAsSyncable(ClientboundFarmStationSoulPacket::new);
        SolarSoul.SOLAR.subscribeAsSyncable(ClientboundSolarSoulPacket::new);

        // TODO: Tidy up this class.
        final PayloadRegistrations registrar = PayloadRegistrations.create(PROTOCOL_VERSION);

        registrar.toClient(ClientboundSyncTravelDataPacket.TYPE, ClientboundSyncTravelDataPacket.STREAM_CODEC,
            ClientPayloadHandler.getInstance()::handleSyncTravelDataPacket);

        registrar.toClient(ClientboundTravelTargetUpdatedPacket.TYPE, ClientboundTravelTargetUpdatedPacket.STREAM_CODEC,
            ClientPayloadHandler.getInstance()::handleAddTravelTarget);

        registrar.toClient(ClientboundTravelTargetRemovedPacket.TYPE, ClientboundTravelTargetRemovedPacket.STREAM_CODEC,
            ClientPayloadHandler.getInstance()::handleRemoveTravelTarget);

        registrar.toClient(ClientBoundSyncCapacitorBankPacket.TYPE, ClientBoundSyncCapacitorBankPacket.STREAM_CODEC,
            ClientPayloadHandler.getInstance()::handleSyncCapacitorBankPacket);

        registrar.toClient(ClientBoundRemoveCapacitorBankPacket.TYPE, ClientBoundRemoveCapacitorBankPacket.STREAM_CODEC,
            ClientPayloadHandler.getInstance()::handleRemoveCapacitorBankPacket);

        registrar.toServer(ServerboundUpdateCoordinateSelectionNameMenuPacket.TYPE, ServerboundUpdateCoordinateSelectionNameMenuPacket.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleCoordinateSelectionName);

        registrar.toServer(ServerboundRequestTravelPacket.TYPE, ServerboundRequestTravelPacket.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleTravelRequest);

        registrar.toServer(ServerboundRequestShortTravelPacket.TYPE, ServerboundRequestShortTravelPacket.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleShortTravelRequest);

        registrar.toServer(ServerboundSetFluidFilterSlotPacket.TYPE, ServerboundSetFluidFilterSlotPacket.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleSetFluidFilterSlot);

        registrar.toServer(ServerboundSetGhostSlotPacket.TYPE, ServerboundSetGhostSlotPacket.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleSetGhostSlot);

        registrar.toServer(ServerboundSetItemFilterSlotPacket.TYPE, ServerboundSetItemFilterSlotPacket.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleSetItemFilterSlot);

        registrar.toServer(ServerboundDoubleChannelPacket.TYPE, ServerboundDoubleChannelPacket.STREAM_CODEC,
            ConduitServerPayloadHandler.getInstance()::handleDoubleChannelFilter);

        registrar.toServer(ServerboundTimerFilterPacket.TYPE, ServerboundTimerFilterPacket.STREAM_CODEC,
            ConduitServerPayloadHandler.getInstance()::handleTimerFilter);

        registrar.toServer(ServerboundToggleMagnetPacket.TYPE, ServerboundToggleMagnetPacket.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleMagnetToggle);

        registrar.toServer(ServerboundCountFilterPacket.TYPE, ServerboundCountFilterPacket.STREAM_CODEC,
            ConduitServerPayloadHandler.getInstance()::handleCountFilter);

        registrar.toClient(ClientboundConduitExtraGuiDataPacket.TYPE, ClientboundConduitExtraGuiDataPacket.STREAM_CODEC,
            ConduitClientPayloadHandler.getInstance()::handle);

        registrar.toClient(ClientboundConduitListPacket.TYPE, ClientboundConduitListPacket.STREAM_CODEC, ConduitClientPayloadHandler.getInstance()::handle);

        // Same handler on both sides, as in 1.21.1. NeoForge 26's single-handler playBidirectional only registers the
        // server side, which left the client without a handler for the config the server sends back.
        registrar.bidirectional(SetConduitConnectionConfigPacket.TYPE, SetConduitConnectionConfigPacket.STREAM_CODEC,
            ConduitCommonPayloadHandler.getInstance()::handle, ConduitCommonPayloadHandler.getInstance()::handle);

        registrar.toServer(ServerboundOpenConduitFilterMenu.TYPE, ServerboundOpenConduitFilterMenu.STREAM_CODEC,
            ConduitServerPayloadHandler.getInstance()::handle);

        registrar.toServer(ServerboundSyncProbeStatePacket.TYPE, ServerboundSyncProbeStatePacket.STREAM_CODEC,
            ConduitServerPayloadHandler.getInstance()::handle);

        registrar.toClient(ClientboundPoweredSpawnerSoulPacket.TYPE, ClientboundPoweredSpawnerSoulPacket.STREAM_CODEC,
            MachinePayloadHandler.Client.getInstance()::handlePoweredSpawnerSoul);

        registrar.toClient(ClientboundSoulEngineSoulPacket.TYPE, ClientboundSoulEngineSoulPacket.STREAM_CODEC,
            MachinePayloadHandler.Client.getInstance()::handleSoulEngineSoul);

        registrar.toClient(ClientboundFarmStationSoulPacket.TYPE, ClientboundFarmStationSoulPacket.STREAM_CODEC,
            MachinePayloadHandler.Client.getInstance()::handleFarmingStationSoul);

        registrar.toClient(ClientboundSolarSoulPacket.TYPE, ClientboundSolarSoulPacket.STREAM_CODEC,
            MachinePayloadHandler.Client.getInstance()::handleSolarSoul);

        registrar.toServer(ServerboundUpdateCrafterTemplatePacket.TYPE, ServerboundUpdateCrafterTemplatePacket.STREAM_CODEC,
            MachinePayloadHandler.Server.getInstance()::updateCrafterTemplate);

        registrar.toServer(ServerboundCycleIOConfigPacket.TYPE, ServerboundCycleIOConfigPacket.STREAM_CODEC,
            MachinePayloadHandler.Server.getInstance()::handleCycleIOConfigPacket);

        registrar.toServer(ServerboundEnderfaceInteractPacket.TYPE, ServerboundEnderfaceInteractPacket.STREAM_CODEC,
            MachinePayloadHandler.Server.getInstance()::handleEnderfaceInteract);

        registrar.toServer(ServerboundTransferItemsPacket.TYPE, ServerboundTransferItemsPacket.STREAM_CODEC,
            MachinePayloadHandler.Server.getInstance()::handleTransferItems);

        Services.NETWORKING.register(registrar);
    }

}
