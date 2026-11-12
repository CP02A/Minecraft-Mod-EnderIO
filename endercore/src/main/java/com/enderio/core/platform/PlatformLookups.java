package com.enderio.core.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Creates lookups for Ender IO's own API types (its "capabilities"), and invalidates cached block lookups.
 * <p>
 * Lookups are interned by id, type and context on both loaders: creating the same lookup twice returns an equivalent
 * object. Ids use the mod's own namespace. Item, fluid and energy handlers are not created here; they go through
 * {@link PlatformTransfer}, which maps them to each loader's standard transfer API.
 */
public interface PlatformLookups {

    /**
     * A block lookup queried with the side being accessed (null for "no particular side").
     */
    <T> BlockLookup<T, @Nullable Direction> sidedBlock(Identifier id, Class<T> type);

    /**
     * A block lookup without context; query with {@code null}.
     */
    <T> BlockLookup<T, @Nullable Void> block(Identifier id, Class<T> type);

    /**
     * An item lookup without context; query with {@code null}.
     */
    <T> ItemLookup<T, @Nullable Void> item(Identifier id, Class<T> type);

    /**
     * Tells cached block lookups at {@code pos} that what the block exposes may have changed (e.g. a side config or
     * IO mode changed). NeoForge: {@code Level#invalidateCapabilities}. Fabric: notifies the invalidation listeners
     * of caches at {@code pos} ({@code FabricLookupInvalidation}); Fabric's caches revalidate their provider on
     * their own.
     */
    void invalidate(Level level, BlockPos pos);
}
