package com.enderio.core.platform.fabric;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Invalidation listeners for cached block lookups on Fabric, the counterpart of NeoForge's
 * {@code Level#registerCapabilityListener}/{@code Level#invalidateCapabilities}.
 * <p>
 * Fabric's {@code BlockApiCache} keeps its block entity and provider up to date on its own, but it has no listeners:
 * code that caches what it derived from a lookup (conduit connections, a solar panel's push targets) needs to be told.
 * Listeners fire in the cases NeoForge invalidates automatically (chunk load/unload, block entity load/unload, which
 * includes placement and removal) and when {@link FabricPlatformLookups#invalidate} is called (e.g. an IO config
 * change, which causes no block update).
 * <p>
 * Server thread only. Listeners are held until their {@code isValid} turns false; a periodic sweep drops those.
 */
public final class FabricLookupInvalidation {
    /**
     * A registered listener. Returns false once it no longer wants notifications (it is then dropped).
     */
    @FunctionalInterface
    public interface Listener {
        boolean onInvalidate();

        /**
         * Whether the listener still wants notifications, checked by the periodic sweep without notifying.
         */
        default boolean isValid() {
            return true;
        }
    }

    private static final int SWEEP_INTERVAL = 200;

    /** level -> chunk -> block pos -> listeners. */
    private static final Map<ServerLevel, Long2ObjectMap<Long2ObjectMap<List<Listener>>>> LISTENERS = new WeakHashMap<>();

    private static boolean initialized;

    private FabricLookupInvalidation() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }

        initialized = true;
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> invalidate(level, blockEntity.getBlockPos()));
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((blockEntity, level) -> invalidate(level, blockEntity.getBlockPos()));
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> invalidateChunk(level, chunk.getPos().pack()));
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> invalidateChunk(level, chunk.getPos().pack()));
        ServerLevelEvents.UNLOAD.register((server, level) -> LISTENERS.remove(level));
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.getGameTime() % SWEEP_INTERVAL == 0) {
                sweep(level);
            }
        });
    }

    public static void register(ServerLevel level, BlockPos pos, Listener listener) {
        LISTENERS.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>())
            .computeIfAbsent(ChunkPos.pack(pos), c -> new Long2ObjectOpenHashMap<>())
            .computeIfAbsent(pos.asLong(), p -> new ArrayList<>())
            .add(listener);
    }

    public static void invalidate(ServerLevel level, BlockPos pos) {
        var byChunk = LISTENERS.get(level);
        if (byChunk == null) {
            return;
        }

        long chunk = ChunkPos.pack(pos);
        var byPos = byChunk.get(chunk);
        if (byPos == null) {
            return;
        }

        long key = pos.asLong();
        var listeners = byPos.get(key);
        if (listeners == null) {
            return;
        }

        if (notify(listeners)) {
            byPos.remove(key);
            if (byPos.isEmpty()) {
                byChunk.remove(chunk);
            }
        }
    }

    private static void invalidateChunk(ServerLevel level, long chunk) {
        var byChunk = LISTENERS.get(level);
        if (byChunk == null) {
            return;
        }

        var byPos = byChunk.get(chunk);
        if (byPos == null) {
            return;
        }

        // Copy the keys: a listener may register new listeners.
        for (long key : byPos.keySet().toLongArray()) {
            var listeners = byPos.get(key);
            if (listeners != null && notify(listeners)) {
                byPos.remove(key);
            }
        }

        if (byPos.isEmpty()) {
            byChunk.remove(chunk);
        }
    }

    /**
     * Notifies a copy of {@code listeners} (a listener may register new ones) and drops the invalid ones.
     *
     * @return whether the list is now empty.
     */
    private static boolean notify(List<Listener> listeners) {
        List<Listener> dropped = null;
        for (Listener listener : List.copyOf(listeners)) {
            if (!listener.onInvalidate()) {
                if (dropped == null) {
                    dropped = new ArrayList<>();
                }

                dropped.add(listener);
            }
        }

        if (dropped != null) {
            listeners.removeAll(dropped);
        }

        return listeners.isEmpty();
    }

    private static void sweep(ServerLevel level) {
        var byChunk = LISTENERS.get(level);
        if (byChunk == null) {
            return;
        }

        byChunk.values().removeIf(byPos -> {
            byPos.values().removeIf(listeners -> {
                listeners.removeIf(listener -> !listener.isValid());
                return listeners.isEmpty();
            });
            return byPos.isEmpty();
        });
    }

    /**
     * @return the number of listeners registered at {@code pos} (tests).
     */
    public static int listenerCount(ServerLevel level, BlockPos pos) {
        var byChunk = LISTENERS.get(level);
        var byPos = byChunk != null ? byChunk.get(ChunkPos.pack(pos)) : null;
        var listeners = byPos != null ? byPos.get(pos.asLong()) : null;
        return listeners != null ? listeners.size() : 0;
    }
}
