package com.enderio.core.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * A loader lookup for one of Ender IO's own API types on blocks (side config, soul handlers, ...), created with
 * {@link PlatformLookups}.
 * <p>
 * NeoForge: a {@code BlockCapability} with the same id, type and context, so it interoperates with code that still
 * uses the capability directly. Fabric: a {@code BlockApiLookup}.
 *
 * @param <T> the API type.
 * @param <C> the query context: {@code Direction} (nullable) for sided lookups, {@code Void} for unsided ones.
 */
public interface BlockLookup<T, C> {
    Identifier id();

    Class<T> type();

    @Nullable
    T find(Level level, BlockPos pos, C context);

    /**
     * Lookup with the block state and block entity already known (either may be null and is then fetched).
     */
    @Nullable
    T find(Level level, BlockPos pos, @Nullable BlockState state, @Nullable BlockEntity blockEntity, C context);

    /**
     * Exposes the API on a block entity type. Register during mod construction.
     */
    <BE extends BlockEntity> void registerBlockEntity(Supplier<? extends BlockEntityType<BE>> type,
        Provider<? super BE, C, T> provider);

    default BlockLookupCache<T> createCache(ServerLevel level, BlockPos pos, C context) {
        return createCache(level, pos, context, () -> true, () -> {
        });
    }

    /**
     * @param isValid              whether the cache is still wanted; once false, the listener is dropped.
     * @param invalidationListener called when the result of the lookup may have changed.
     */
    BlockLookupCache<T> createCache(ServerLevel level, BlockPos pos, C context, BooleanSupplier isValid,
        Runnable invalidationListener);

    @FunctionalInterface
    interface Provider<O, C, T> {
        @Nullable
        T get(O object, C context);
    }
}
