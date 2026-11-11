package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.BlockLookupCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * A {@link BlockCapabilityCache} whose result is converted on every {@link #get()} (e.g. wrapped as an Ender IO
 * transfer interface).
 */
public final class NeoForgeBlockLookupCache<N, T> implements BlockLookupCache<T> {
    private final BlockCapabilityCache<N, ?> cache;
    private final Function<? super N, ? extends T> convert;

    public NeoForgeBlockLookupCache(BlockCapabilityCache<N, ?> cache, Function<? super N, ? extends T> convert) {
        this.cache = cache;
        this.convert = convert;
    }

    public static <T> NeoForgeBlockLookupCache<T, T> of(BlockCapabilityCache<T, ?> cache) {
        return new NeoForgeBlockLookupCache<>(cache, Function.identity());
    }

    public BlockCapabilityCache<N, ?> capabilityCache() {
        return cache;
    }

    @Override
    public ServerLevel level() {
        return cache.level();
    }

    @Override
    public BlockPos pos() {
        return cache.pos();
    }

    @Override
    public @Nullable T get() {
        N value = cache.getCapability();
        return value != null ? convert.apply(value) : null;
    }
}
