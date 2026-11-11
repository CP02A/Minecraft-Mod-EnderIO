package com.enderio.core.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * A cached lookup of a handler at one position and side of a server level, created by
 * {@link BlockLookup#createCache} or {@code PlatformTransfer.cache*}.
 * <p>
 * NeoForge: {@code BlockCapabilityCache}. Fabric: {@code BlockApiCache}.
 * Keep the cache for as long as the position is of interest and call {@link #get()} each time the handler is
 * needed; the cache returns the current handler, or null when there is none.
 */
public interface BlockLookupCache<T> {
    ServerLevel level();

    BlockPos pos();

    @Nullable
    T get();
}
