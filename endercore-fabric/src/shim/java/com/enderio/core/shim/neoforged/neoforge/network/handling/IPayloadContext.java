package com.enderio.core.shim.neoforged.neoforge.network.handling;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Fabric shim of NeoForge's {@code IPayloadContext}, the context passed to payload handlers registered through
 * {@code PayloadRegistrations}. Implemented by the Fabric networking service over Fabric's server/client play
 * networking contexts. Written for Ender IO against the public NeoForge API shape; NeoForge's connection and
 * configuration-task methods are not shimmed.
 * <p>
 * Fabric runs play payload handlers on the game thread, so {@link #enqueueWork} runs the task immediately when called
 * from the handler, as NeoForge does on the main thread.
 */
public interface IPayloadContext {
    /**
     * @return the player that sent the payload (server) or the local player (client).
     */
    Player player();

    /**
     * Sends a payload back to the other side.
     */
    void reply(CustomPacketPayload payload);

    void disconnect(Component reason);

    CompletableFuture<Void> enqueueWork(Runnable task);

    <T> CompletableFuture<T> enqueueWork(Supplier<T> task);

    /**
     * @return {@link PacketFlow#SERVERBOUND} for payloads handled on the server, {@link PacketFlow#CLIENTBOUND} on the
     *         client.
     */
    PacketFlow flow();
}
