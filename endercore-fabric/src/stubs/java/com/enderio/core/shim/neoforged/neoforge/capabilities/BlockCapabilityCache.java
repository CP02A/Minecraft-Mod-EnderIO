package com.enderio.core.shim.neoforged.neoforge.capabilities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code BlockCapabilityCache}; see {@link BlockCapability}. Shared code uses
 * {@code PlatformTransfer.cache*} / {@code BlockLookup#createCache} instead.
 */
@Deprecated
public final class BlockCapabilityCache<T, C> {
    private BlockCapabilityCache() {
    }

    public static <T, C> BlockCapabilityCache<T, C> create(BlockCapability<T, C> capability, ServerLevel level,
        BlockPos pos, C context) {
        throw new UnsupportedOperationException("NeoForge capability caches do not exist on Fabric");
    }

    @Nullable
    public T getCapability() {
        throw new UnsupportedOperationException();
    }
}
