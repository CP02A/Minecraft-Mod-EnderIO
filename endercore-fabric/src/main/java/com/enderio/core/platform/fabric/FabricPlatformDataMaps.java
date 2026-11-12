package com.enderio.core.platform.fabric;

import com.enderio.core.EnderCore;
import com.enderio.core.platform.DataMapSpec;
import com.enderio.core.platform.EnderDataMap;
import com.enderio.core.platform.PlatformDataMaps;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleReloadListener;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Data maps on Fabric (no Fabric API equivalent): Ender IO's own reload listener reads NeoForge's file format and
 * location ({@code data/<ns>/data_maps/<registry path>/<name>.json}, see {@link PlatformDataMaps}), so the generated
 * files are shared by both loaders.
 * <ul>
 *     <li>The reload listener ({@code endercore:data_maps}) only reads the JSON of every pack, lowest priority
 *     first.</li>
 *     <li>Values are decoded and resolved (ids, {@code #tags}) when the server's tags are bound
 *     ({@code CommonLifecycleEvents.TAGS_LOADED}, after every server reload), as NeoForge does after tag loading.</li>
 *     <li>Maps with a network codec are sent to each player on datapack sync (login and {@code /reload}) with the
 *     {@code endercore:data_map} payload. A client connected to its own integrated server keeps the server's
 *     values (same JVM).</li>
 * </ul>
 * Not supported (Ender IO does not use them): custom mergers/removers (later values replace earlier ones, removers
 * always remove), {@code neoforge:conditions} on data map files (ignored), mandatory sync (Fabric only sends payloads
 * the client registered; {@code NetworkVersionCheck} already rejects clients without endercore).
 */
public final class FabricPlatformDataMaps implements PlatformDataMaps {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<Identifier, FabricDataMap<?, ?>> MAPS = new ConcurrentHashMap<>();
    /** Raw files of the last server reload, per data map id (lowest priority pack first). */
    private static volatile Map<Identifier, List<JsonElement>> loadedFiles = Map.of();

    @Override
    public <R, T> EnderDataMap<R, T> register(DataMapSpec<R, T> spec) {
        FabricDataMap<R, T> map = new FabricDataMap<>(spec);
        if (MAPS.putIfAbsent(spec.id(), map) != null) {
            throw new IllegalArgumentException("Data map " + spec.id() + " is already registered");
        }

        return map;
    }

    /**
     * Called by endercore's {@code main} entry point.
     */
    static void init() {
        PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.STREAM_CODEC);
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(EnderCore.loc("data_maps"), new Loader());

        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
            if (!client) {
                resolveAll(registries);
            }
        });
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> sendTo(player));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAll());
    }

    /**
     * @return the data map registered as {@code id}, or null.
     */
    @Nullable
    public static FabricDataMap<?, ?> get(Identifier id) {
        return MAPS.get(id);
    }

    /**
     * Forgets every value (server stopped, or the client left a remote server).
     */
    public static void clearAll() {
        MAPS.values().forEach(map -> map.values = Map.of());
    }

    /**
     * NeoForge's folder for a registry: {@code data_maps/<path>} for {@code minecraft:} registries, otherwise
     * {@code data_maps/<namespace>/<path>}.
     */
    public static Identifier fileLocation(DataMapSpec<?, ?> spec) {
        Identifier registry = spec.registry().identifier();
        String folder = registry.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) ? registry.getPath()
            : registry.getNamespace() + "/" + registry.getPath();
        return Identifier.fromNamespaceAndPath(spec.id().getNamespace(),
            "data_maps/" + folder + "/" + spec.id().getPath() + ".json");
    }

    private static Map<Identifier, List<JsonElement>> read(ResourceManager resourceManager) {
        Map<Identifier, List<JsonElement>> result = new HashMap<>();
        for (FabricDataMap<?, ?> map : MAPS.values()) {
            Identifier location = fileLocation(map.spec);
            List<JsonElement> files = new ArrayList<>();
            for (Resource resource : resourceManager.getResourceStack(location)) {
                try (Reader reader = resource.openAsReader()) {
                    files.add(JsonParser.parseReader(reader));
                } catch (Exception e) {
                    LOGGER.error("Failed to read data map file {} from pack {}", location, resource.sourcePackId(), e);
                }
            }

            result.put(map.spec.id(), List.copyOf(files));
        }

        return result;
    }

    private static void resolveAll(RegistryAccess registries) {
        Map<Identifier, List<JsonElement>> files = loadedFiles;
        DynamicOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries);
        for (FabricDataMap<?, ?> map : MAPS.values()) {
            map.resolve(registries, files.getOrDefault(map.spec.id(), List.of()), ops);
        }
    }

    /**
     * Builds the values of {@code spec} from its files, NeoForge's way: per file, {@code "replace": true} drops what
     * earlier files set, then {@code values} are added (later values replace earlier ones), then {@code remove}
     * entries are removed. Ids and tags that do not exist are skipped. Files that fail to decode are logged and
     * skipped.
     *
     * @param files the files, lowest priority first.
     */
    public static <R, T> Map<ResourceKey<R>, T> build(DataMapSpec<R, T> spec, List<JsonElement> files,
        Registry<R> registry, DynamicOps<JsonElement> ops) {
        Map<ResourceKey<R>, T> result = new LinkedHashMap<>();
        for (JsonElement file : files) {
            try {
                apply(spec, file, registry, ops, result);
            } catch (RuntimeException e) {
                LOGGER.error("Skipping invalid file of data map {}: {}", spec.id(), e.getMessage());
            }
        }

        return Collections.unmodifiableMap(result);
    }

    private static <R, T> void apply(DataMapSpec<R, T> spec, JsonElement element, Registry<R> registry,
        DynamicOps<JsonElement> ops, Map<ResourceKey<R>, T> result) {
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("not a JSON object");
        }

        JsonObject file = element.getAsJsonObject();
        // Decode everything first, so a broken file changes nothing.
        Map<String, T> values = new LinkedHashMap<>();
        if (file.has("values")) {
            for (var entry : file.getAsJsonObject("values").entrySet()) {
                values.put(entry.getKey(), decodeValue(spec.codec(), entry.getValue(), ops));
            }
        }

        List<String> removals = new ArrayList<>();
        JsonElement remove = file.get("remove");
        if (remove != null) {
            if (remove.isJsonArray()) {
                remove.getAsJsonArray().forEach(key -> removals.add(key.getAsString()));
            } else if (remove.isJsonObject() && spec.removable()) {
                // Targeted removers: the default remover removes the whole value.
                removals.addAll(remove.getAsJsonObject().keySet());
            } else {
                throw new IllegalArgumentException("\"remove\" must be a list"
                    + (spec.removable() ? " or an object of removers" : ""));
            }
        }

        if (file.has("replace") && file.get("replace").getAsBoolean()) {
            result.clear();
        }

        values.forEach((key, value) -> forEachTarget(registry, key, target -> result.put(target, value)));
        removals.forEach(key -> forEachTarget(registry, key, result::remove));
    }

    /**
     * A value is either the plain value or {@code {"value": value, "replace": bool}}.
     */
    private static <T> T decodeValue(Codec<T> codec, JsonElement json, DynamicOps<JsonElement> ops) {
        if (json.isJsonObject() && json.getAsJsonObject().has("value")
            && json.getAsJsonObject().keySet().stream().allMatch(k -> k.equals("value") || k.equals("replace"))) {
            var wrapped = codec.parse(ops, json.getAsJsonObject().get("value"));
            if (wrapped.isSuccess()) {
                return wrapped.getOrThrow();
            }
        }

        return codec.parse(ops, json).getOrThrow(message -> new IllegalArgumentException("value " + json + ": " + message));
    }

    private static <R> void forEachTarget(Registry<R> registry, String key, Consumer<ResourceKey<R>> action) {
        if (key.startsWith("#")) {
            TagKey<R> tag = TagKey.create(registry.key(), Identifier.parse(key.substring(1)));
            registry.get(tag).ifPresent(holders -> holders.forEach(holder -> holder.unwrapKey().ifPresent(action)));
        } else {
            ResourceKey<R> id = ResourceKey.create(registry.key(), Identifier.parse(key));
            if (registry.containsKey(id)) {
                action.accept(id);
            }
        }
    }

    private static void sendTo(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, SyncPayload.TYPE)) {
            return;
        }

        for (FabricDataMap<?, ?> map : MAPS.values()) {
            if (map.spec.networkCodec() != null) {
                ServerPlayNetworking.send(player, new SyncPayload(map.spec.id(), Map.copyOf(map.values)));
            }
        }
    }

    public static final class FabricDataMap<R, T> implements EnderDataMap<R, T> {
        private final DataMapSpec<R, T> spec;
        private volatile Map<ResourceKey<R>, T> values = Map.of();
        @Nullable
        private StreamCodec<RegistryFriendlyByteBuf, T> streamCodec;

        private FabricDataMap(DataMapSpec<R, T> spec) {
            this.spec = spec;
        }

        public DataMapSpec<R, T> spec() {
            return spec;
        }

        @Override
        public Identifier id() {
            return spec.id();
        }

        @Override
        public ResourceKey<Registry<R>> registry() {
            return spec.registry();
        }

        @Override
        public @Nullable T get(Holder<R> holder) {
            Optional<ResourceKey<R>> key = holder.unwrapKey();
            return key.map(values::get).orElse(null);
        }

        @Override
        public Map<ResourceKey<R>, T> all(Registry<R> registry) {
            return values;
        }

        private void resolve(RegistryAccess registries, List<JsonElement> files, DynamicOps<JsonElement> ops) {
            Optional<? extends Registry<R>> registry = registries.lookup(spec.registry());
            if (registry.isEmpty()) {
                LOGGER.error("Registry {} of data map {} does not exist", spec.registry().identifier(), spec.id());
                values = Map.of();
                return;
            }

            values = build(spec, files, registry.get(), ops);
        }

        /**
         * Replaces the values with ones received from the server (client only).
         */
        @SuppressWarnings("unchecked")
        public void setSynced(Map<ResourceKey<?>, ?> synced) {
            values = Collections.unmodifiableMap((Map<ResourceKey<R>, T>) (Map<?, ?>) synced);
        }

        private StreamCodec<RegistryFriendlyByteBuf, T> streamCodec() {
            if (streamCodec == null) {
                streamCodec = ByteBufCodecs.fromCodecWithRegistries(java.util.Objects.requireNonNull(spec.networkCodec(),
                    "networkCodec"));
            }

            return streamCodec;
        }

        @SuppressWarnings("unchecked")
        private void encode(RegistryFriendlyByteBuf buf, Map<ResourceKey<?>, ?> entries) {
            buf.writeVarInt(entries.size());
            entries.forEach((key, value) -> {
                buf.writeIdentifier(key.identifier());
                streamCodec().encode(buf, (T) value);
            });
        }

        private Map<ResourceKey<?>, ?> decode(RegistryFriendlyByteBuf buf) {
            int size = buf.readVarInt();
            Map<ResourceKey<?>, Object> entries = new LinkedHashMap<>();
            for (int i = 0; i < size; i++) {
                ResourceKey<R> key = ResourceKey.create(spec.registry(), buf.readIdentifier());
                entries.put(key, streamCodec().decode(buf));
            }

            return entries;
        }
    }

    /**
     * The values of one synced data map ({@code endercore:data_map}, server to client).
     */
    public record SyncPayload(Identifier dataMap, Map<ResourceKey<?>, ?> values) implements CustomPacketPayload {
        public static final Type<SyncPayload> TYPE = new Type<>(EnderCore.loc("data_map"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeIdentifier(payload.dataMap());
                map(payload.dataMap()).encode(buf, payload.values());
            },
            buf -> {
                Identifier id = buf.readIdentifier();
                return new SyncPayload(id, map(id).decode(buf));
            });

        private static FabricDataMap<?, ?> map(Identifier id) {
            FabricDataMap<?, ?> map = MAPS.get(id);
            if (map == null || map.spec.networkCodec() == null) {
                throw new DecoderException("Unknown synced data map " + id);
            }

            return map;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final class Loader extends SimpleReloadListener<Map<Identifier, List<JsonElement>>> {
        @Override
        protected Map<Identifier, List<JsonElement>> prepare(PreparableReloadListener.SharedState state) {
            return read(state.resourceManager());
        }

        @Override
        protected void apply(Map<Identifier, List<JsonElement>> files, PreparableReloadListener.SharedState state) {
            loadedFiles = files;
        }
    }
}
