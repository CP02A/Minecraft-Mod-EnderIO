package com.enderio.core.platform.fabric;

import com.enderio.core.platform.BlockLookupCache;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * A {@link BlockLookupCache} over a Fabric {@link BlockApiCache}, queried with a fixed context and converted with
 * {@code wrap} (e.g. a Fabric {@code Storage} to an Ender IO handler).
 * <p>
 * With an invalidation listener (see {@link FabricLookupInvalidation}) it behaves like NeoForge's
 * {@code BlockCapabilityCache}: the listener is only notified once {@link #get()} has been called since the last
 * notification, and is dropped once {@code isValid} is false.
 */
public final class FabricBlockLookupCache<A, C, T> implements BlockLookupCache<T> {
    private final BlockApiCache<A, C> cache;
    private final C context;
    private final Function<? super A, ? extends T> wrap;

    /** Whether {@link #get()} was called since the last notification. */
    private boolean armed;

    public FabricBlockLookupCache(BlockApiCache<A, C> cache, C context, Function<? super A, ? extends T> wrap) {
        this.cache = cache;
        this.context = context;
        this.wrap = wrap;
    }

    /**
     * A cache that notifies {@code invalidationListener} when what the lookup finds may have changed.
     */
    public static <A, C, T> FabricBlockLookupCache<A, C, T> withListener(BlockApiCache<A, C> cache, C context,
        Function<? super A, ? extends T> wrap, BooleanSupplier isValid, Runnable invalidationListener) {
        FabricBlockLookupCache<A, C, T> result = new FabricBlockLookupCache<>(cache, context, wrap);
        FabricLookupInvalidation.register(cache.getLevel(), cache.getPos().immutable(), new FabricLookupInvalidation.Listener() {
            @Override
            public boolean onInvalidate() {
                if (!result.armed) {
                    return isValid.getAsBoolean();
                }

                result.armed = false;
                if (!isValid.getAsBoolean()) {
                    return false;
                }

                invalidationListener.run();
                return true;
            }

            @Override
            public boolean isValid() {
                return isValid.getAsBoolean();
            }
        });
        return result;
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
        armed = true;
        A api = cache.find(context);
        return api != null ? wrap.apply(api) : null;
    }
}
