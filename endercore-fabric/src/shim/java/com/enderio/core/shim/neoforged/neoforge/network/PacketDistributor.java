package com.enderio.core.shim.neoforged.neoforge.network;

import com.enderio.core.platform.Services;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Fabric shim of NeoForge's {@code PacketDistributor}: sends play payloads to clients with
 * {@link ServerPlayNetworking#send} and Fabric's {@link PlayerLookup}. Written for Ender IO against the public NeoForge
 * API shape. NeoForge bundles several payloads into one packet; this shim sends them one after another, in order.
 */
public final class PacketDistributor {
    private PacketDistributor() {
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload, CustomPacketPayload... payloads) {
        send(List.of(player), payload, payloads);
    }

    public static void sendToPlayersInDimension(ServerLevel level, CustomPacketPayload payload,
        CustomPacketPayload... payloads) {
        send(PlayerLookup.level(level), payload, payloads);
    }

    public static void sendToPlayersNear(ServerLevel level, @org.jetbrains.annotations.Nullable ServerPlayer excluded,
        double x, double y, double z, double radius, CustomPacketPayload payload, CustomPacketPayload... payloads) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer player : PlayerLookup.level(level)) {
            if (player != excluded && player.distanceToSqr(x, y, z) < radius * radius) {
                players.add(player);
            }
        }

        send(players, payload, payloads);
    }

    public static void sendToAllPlayers(CustomPacketPayload payload, CustomPacketPayload... payloads) {
        MinecraftServer server = Services.PLATFORM.currentServer();
        if (server == null) {
            throw new IllegalStateException("Cannot send to all players: no server is running");
        }

        send(PlayerLookup.all(server), payload, payloads);
    }

    public static void sendToPlayersTrackingEntity(Entity entity, CustomPacketPayload payload,
        CustomPacketPayload... payloads) {
        send(PlayerLookup.tracking(entity), payload, payloads);
    }

    public static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload,
        CustomPacketPayload... payloads) {
        List<ServerPlayer> players = new ArrayList<>(PlayerLookup.tracking(entity));
        if (entity instanceof ServerPlayer self && !players.contains(self)) {
            players.add(self);
        }

        send(players, payload, payloads);
    }

    public static void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload,
        CustomPacketPayload... payloads) {
        send(PlayerLookup.tracking(level, chunkPos), payload, payloads);
    }

    private static void send(Collection<ServerPlayer> players, CustomPacketPayload payload,
        CustomPacketPayload... payloads) {
        for (ServerPlayer player : players) {
            ServerPlayNetworking.send(player, payload);
            for (CustomPacketPayload extra : payloads) {
                ServerPlayNetworking.send(player, extra);
            }
        }
    }
}
