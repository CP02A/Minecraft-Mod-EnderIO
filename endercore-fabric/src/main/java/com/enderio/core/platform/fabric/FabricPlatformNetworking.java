package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PayloadRegistrations;
import com.enderio.core.platform.PlatformNetworking;
import com.enderio.core.shim.neoforged.neoforge.network.handling.IPayloadContext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Registers payload types with {@link PayloadTypeRegistry} and server receivers with {@link ServerPlayNetworking}
 * right away (Fabric allows this during mod initialization). Client receivers are registered by the client entry
 * point ({@code FabricClientNetworking}), so a dedicated server never loads client classes.
 * <p>
 * Fabric has no per-mod protocol version check: {@link PayloadRegistrations#version()} is not enforced. A client
 * without Ender IO simply cannot receive Ender IO payloads (Fabric only sends payloads the other side registered).
 */
public final class FabricPlatformNetworking implements PlatformNetworking {
    /** Client-bound entries, registered by the client entry point (immediately once it has run). */
    private static final List<PayloadRegistrations.Entry<?>> CLIENT_ENTRIES = new CopyOnWriteArrayList<>();
    private static volatile Consumer<PayloadRegistrations.Entry<?>> clientRegistrar;

    @Override
    public void register(PayloadRegistrations payloads) {
        for (PayloadRegistrations.Entry<?> entry : payloads.entries()) {
            register(entry);
        }
    }

    private static <T extends CustomPacketPayload> void register(PayloadRegistrations.Entry<T> entry) {
        switch (entry.direction()) {
        case TO_CLIENT -> PayloadTypeRegistry.clientboundPlay().register(entry.type(), entry.codec());
        case TO_SERVER -> PayloadTypeRegistry.serverboundPlay().register(entry.type(), entry.codec());
        case BIDIRECTIONAL -> {
            PayloadTypeRegistry.clientboundPlay().register(entry.type(), entry.codec());
            PayloadTypeRegistry.serverboundPlay().register(entry.type(), entry.codec());
        }
        }

        if (entry.serverHandler() != null) {
            var handler = entry.serverHandler();
            ServerPlayNetworking.registerGlobalReceiver(entry.type(),
                (payload, context) -> handler.handle(payload, new ServerContext(context)));
        }

        if (entry.clientHandler() != null) {
            var registrar = clientRegistrar;
            if (registrar != null) {
                registrar.accept(entry);
            } else {
                CLIENT_ENTRIES.add(entry);
            }
        }
    }

    /**
     * Called by the client entry point: registers queued and future client receivers with {@code registrar}.
     */
    public static synchronized void bindClient(Consumer<PayloadRegistrations.Entry<?>> registrar) {
        clientRegistrar = Objects.requireNonNull(registrar);
        CLIENT_ENTRIES.forEach(registrar);
        CLIENT_ENTRIES.clear();
    }

    /**
     * Fabric runs play payload handlers on the game thread, so work runs immediately.
     */
    public abstract static class GameThreadContext implements IPayloadContext {
        @Override
        public CompletableFuture<Void> enqueueWork(Runnable task) {
            try {
                task.run();
                return CompletableFuture.completedFuture(null);
            } catch (Throwable t) {
                return CompletableFuture.failedFuture(t);
            }
        }

        @Override
        public <T> CompletableFuture<T> enqueueWork(Supplier<T> task) {
            try {
                return CompletableFuture.completedFuture(task.get());
            } catch (Throwable t) {
                return CompletableFuture.failedFuture(t);
            }
        }
    }

    private static final class ServerContext extends GameThreadContext {
        private final ServerPlayNetworking.Context context;

        private ServerContext(ServerPlayNetworking.Context context) {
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
            context.player().connection.disconnect(reason);
        }

        @Override
        public PacketFlow flow() {
            return PacketFlow.SERVERBOUND;
        }
    }
}
