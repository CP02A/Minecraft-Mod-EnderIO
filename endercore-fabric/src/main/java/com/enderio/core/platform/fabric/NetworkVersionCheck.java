package com.enderio.core.platform.fabric;

import com.enderio.core.EnderCore;
import com.enderio.core.platform.PayloadRegistrations;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Enforces {@link PayloadRegistrations#version()} on Fabric, like NeoForge's channel negotiation: during the
 * configuration phase the server sends its {@code namespace -> version} map ({@code endercore:network_versions}), the
 * client answers with its own, and the server disconnects the client if they differ. A client without endercore is
 * disconnected as well, as NeoForge does for required payloads.
 */
public final class NetworkVersionCheck {
    private static final Map<String, String> VERSIONS = Collections.synchronizedMap(new TreeMap<>());

    private NetworkVersionCheck() {
    }

    /**
     * Records the version of every namespace used by {@code payloads}.
     *
     * @throws IllegalArgumentException if a namespace was already registered with a different version.
     */
    static void add(PayloadRegistrations payloads) {
        for (var entry : payloads.entries()) {
            String namespace = entry.type().id().getNamespace();
            String previous = VERSIONS.putIfAbsent(namespace, payloads.version());
            if (previous != null && !previous.equals(payloads.version())) {
                throw new IllegalArgumentException("Network version of " + namespace + " registered as both "
                    + previous + " and " + payloads.version());
            }
        }
    }

    /**
     * This side's versions.
     */
    public static Map<String, String> versions() {
        synchronized (VERSIONS) {
            return Map.copyOf(VERSIONS);
        }
    }

    /**
     * @return a description of every namespace whose version differs or that only one side has; empty if compatible.
     */
    public static List<String> mismatches(Map<String, String> server, Map<String, String> client) {
        List<String> result = new ArrayList<>();
        for (String namespace : new TreeSet<>(union(server, client))) {
            String serverVersion = server.get(namespace);
            String clientVersion = client.get(namespace);
            if (!Objects.equals(serverVersion, clientVersion)) {
                result.add(namespace + " (server " + (serverVersion == null ? "missing" : serverVersion) + ", client "
                    + (clientVersion == null ? "missing" : clientVersion) + ")");
            }
        }

        return result;
    }

    private static java.util.Set<String> union(Map<String, String> a, Map<String, String> b) {
        var set = new TreeSet<>(a.keySet());
        set.addAll(b.keySet());
        return set;
    }

    static Component disconnectReason(List<String> mismatches) {
        return Component.literal("Incompatible Ender IO network versions: " + String.join(", ", mismatches));
    }

    /**
     * Registers the payload and the server side of the check. Called from endercore's main entry point.
     */
    static void init() {
        PayloadTypeRegistry.clientboundConfiguration().register(VersionsPayload.TYPE, VersionsPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundConfiguration().register(VersionsPayload.TYPE, VersionsPayload.STREAM_CODEC);

        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (ServerConfigurationNetworking.canSend(handler, VersionsPayload.TYPE)) {
                handler.addTask(new Task());
            } else if (!versions().isEmpty()) {
                handler.disconnect(Component.literal("This server requires endercore (Ender IO) on the client"));
            }
        });

        ServerConfigurationNetworking.registerGlobalReceiver(VersionsPayload.TYPE, (payload, context) -> {
            ServerConfigurationPacketListenerImpl listener = context.packetListener();
            List<String> mismatches = mismatches(versions(), payload.versions());
            if (mismatches.isEmpty()) {
                listener.completeTask(Task.TYPE);
            } else {
                listener.disconnect(disconnectReason(mismatches));
            }
        });
    }

    private static final class Task implements ConfigurationTask {
        static final Type TYPE = new Type(EnderCore.MOD_ID + ":network_versions");

        @Override
        public void start(Consumer<Packet<?>> sender) {
            sender.accept(ServerConfigurationNetworking.createClientboundPacket(new VersionsPayload(versions())));
        }

        @Override
        public Type type() {
            return TYPE;
        }
    }

    /**
     * {@code namespace -> network version}, sent by both sides during configuration.
     */
    public record VersionsPayload(Map<String, String> versions) implements CustomPacketPayload {
        public static final Type<VersionsPayload> TYPE = new Type<>(EnderCore.loc("network_versions"));

        public static final StreamCodec<FriendlyByteBuf, VersionsPayload> STREAM_CODEC = ByteBufCodecs
            .<FriendlyByteBuf, String, String, Map<String, String>>map(size -> new TreeMap<>(), ByteBufCodecs.STRING_UTF8,
                ByteBufCodecs.STRING_UTF8)
            .map(VersionsPayload::new, VersionsPayload::versions);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
