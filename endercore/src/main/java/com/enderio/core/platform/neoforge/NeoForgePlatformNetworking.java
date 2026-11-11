package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.PayloadRegistrations;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Objects;

/**
 * Queues payloads and registers them in {@link RegisterPayloadHandlersEvent} (see {@link NeoForgeModBusHooks}).
 */
public final class NeoForgePlatformNetworking implements PlatformNetworking {
    static final PendingRegistrations<PayloadRegistrations> PAYLOADS = new PendingRegistrations<>("network payloads");

    @Override
    public void register(PayloadRegistrations payloads) {
        PAYLOADS.add(payloads);
    }

    static void registerAll(RegisterPayloadHandlersEvent event) {
        PAYLOADS.replay(payloads -> {
            PayloadRegistrar registrar = event.registrar(payloads.version());
            payloads.entries().forEach(entry -> register(registrar, entry));
        });
    }

    private static <T extends CustomPacketPayload> void register(PayloadRegistrar registrar,
        PayloadRegistrations.Entry<T> entry) {
        switch (entry.direction()) {
        case TO_CLIENT -> {
            var client = Objects.requireNonNull(entry.clientHandler());
            registrar.playToClient(entry.type(), entry.codec(), client::handle);
        }
        case TO_SERVER -> {
            var server = Objects.requireNonNull(entry.serverHandler());
            registrar.playToServer(entry.type(), entry.codec(), server::handle);
        }
        case BIDIRECTIONAL -> {
            var server = Objects.requireNonNull(entry.serverHandler());
            var client = Objects.requireNonNull(entry.clientHandler());
            registrar.playBidirectional(entry.type(), entry.codec(), server::handle, client::handle);
        }
        }
    }
}
