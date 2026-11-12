package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.PayloadRegistrations;
import com.enderio.core.platform.fabric.FabricPlatformNetworking;
import com.enderio.core.platform.fabric.NetworkVersionCheck;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;

/**
 * Registers the client-side payload receivers queued by {@link FabricPlatformNetworking}.
 */
final class FabricClientNetworking {
    private FabricClientNetworking() {
    }

    static void init() {
        FabricPlatformNetworking.bindClient(FabricClientNetworking::register);
        // Answer the server's network version check with this client's versions.
        ClientConfigurationNetworking.registerGlobalReceiver(NetworkVersionCheck.VersionsPayload.TYPE,
            (payload, context) -> context.responseSender().sendPacket(
                new NetworkVersionCheck.VersionsPayload(NetworkVersionCheck.versions())));
    }

    private static <T extends CustomPacketPayload> void register(PayloadRegistrations.Entry<T> entry) {
        var handler = Objects.requireNonNull(entry.clientHandler());
        ClientPlayNetworking.registerGlobalReceiver(entry.type(),
            (payload, context) -> handler.handle(payload, new ClientContext(context)));
    }

    private static final class ClientContext extends FabricPlatformNetworking.GameThreadContext {
        private final ClientPlayNetworking.Context context;

        private ClientContext(ClientPlayNetworking.Context context) {
            this.context = context;
        }

        @Override
        public Player player() {
            return context.player();
        }

        @Override
        public void reply(CustomPacketPayload payload) {
            context.responseSender().sendPacket(payload);
        }

        @Override
        public void disconnect(Component reason) {
            context.player().connection.getConnection().disconnect(reason);
        }

        @Override
        public PacketFlow flow() {
            return PacketFlow.CLIENTBOUND;
        }
    }
}
