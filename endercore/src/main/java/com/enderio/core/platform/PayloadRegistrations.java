package com.enderio.core.platform;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A mod's play-phase payloads, collected in shared code and registered by {@link PlatformNetworking}.
 * <p>
 * Payload records, their {@code TYPE}s and stream codecs stay shared and unchanged. Handlers receive the shimmed
 * {@link IPayloadContext} ({@code enqueueWork}, {@code player()}, {@code reply}). Sending goes through the shimmed
 * {@code PacketDistributor}/{@code ClientPacketDistributor}, so it is not part of this service.
 */
public final class PayloadRegistrations {
    private final String version;
    private final List<Entry<?>> entries = new ArrayList<>();
    private final Set<Identifier> ids = new HashSet<>();

    private PayloadRegistrations(String version) {
        this.version = version;
    }

    /**
     * @param version the network protocol version; clients and servers with different versions refuse to connect.
     */
    public static PayloadRegistrations create(String version) {
        return new PayloadRegistrations(Objects.requireNonNull(version, "version"));
    }

    public String version() {
        return version;
    }

    public List<Entry<?>> entries() {
        return Collections.unmodifiableList(entries);
    }

    /**
     * A payload the server sends; {@code handler} runs on the client.
     */
    public <T extends CustomPacketPayload> PayloadRegistrations toClient(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, PayloadHandler<T> handler) {
        return add(new Entry<>(Direction.TO_CLIENT, type, codec, null, Objects.requireNonNull(handler)));
    }

    /**
     * A payload the client sends; {@code handler} runs on the server.
     */
    public <T extends CustomPacketPayload> PayloadRegistrations toServer(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, PayloadHandler<T> handler) {
        return add(new Entry<>(Direction.TO_SERVER, type, codec, Objects.requireNonNull(handler), null));
    }

    public <T extends CustomPacketPayload> PayloadRegistrations bidirectional(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, PayloadHandler<T> serverHandler,
        PayloadHandler<T> clientHandler) {
        return add(new Entry<>(Direction.BIDIRECTIONAL, type, codec, Objects.requireNonNull(serverHandler),
            Objects.requireNonNull(clientHandler)));
    }

    private PayloadRegistrations add(Entry<?> entry) {
        if (!ids.add(entry.type().id())) {
            throw new IllegalArgumentException("Payload " + entry.type().id() + " is registered twice");
        }

        entries.add(entry);
        return this;
    }

    public enum Direction {
        TO_CLIENT,
        TO_SERVER,
        BIDIRECTIONAL
    }

    /**
     * @param serverHandler handles the payload on the server; null for {@link Direction#TO_CLIENT}.
     * @param clientHandler handles the payload on the client; null for {@link Direction#TO_SERVER}.
     */
    public record Entry<T extends CustomPacketPayload>(Direction direction, CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, @Nullable PayloadHandler<T> serverHandler,
        @Nullable PayloadHandler<T> clientHandler) {

        public Entry {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(codec, "codec");
        }
    }

    @FunctionalInterface
    public interface PayloadHandler<T extends CustomPacketPayload> {
        void handle(T payload, IPayloadContext context);
    }
}
