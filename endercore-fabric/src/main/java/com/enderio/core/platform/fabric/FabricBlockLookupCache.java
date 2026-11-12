package com.enderio.core.platform.fabric;

import com.enderio.core.platform.BlockLookupCache;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * A {@link BlockLookupCache} over a Fabric {@link BlockApiCache}, queried with a fixed context and converted with
 * {@code wrap} (e.g. a Fabric {@code Storage} to an Ender IO handler).
 */
public final class FabricBlockLookupCache<A, C, T> implements BlockLookupCache<T> {
    private final BlockApiCache<A, C> cache;
    private final C context;
    private final Function<? super A, ? extends T> wrap;

    public FabricBlockLookupCache(BlockApiCache<A, C> cache, C context, Function<? super A, ? extends T> wrap) {
        this.cache = cache;
        this.context = context;
        this.wrap = wrap;
    }

    @Override
    public ServerLevel level() {
        return cache.getLevel();
    }

    @Override
    public BlockPos pos() {
        return cache.getPos();
    }

    @Override
    public @Nullable T get() {
        A api = cache.find(context);
        return api != null ? wrap.apply(api) : null;
    }
}
