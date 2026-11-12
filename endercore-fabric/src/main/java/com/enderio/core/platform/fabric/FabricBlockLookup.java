package com.enderio.core.platform.fabric;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.BlockLookupCache;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiCache;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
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
 * A {@link BlockLookup} backed by a Fabric {@link BlockApiLookup} (interned by Fabric by id, API and context class).
 * Invalidation listeners of {@link #createCache} are notified through {@link FabricLookupInvalidation}.
 */
public final class FabricBlockLookup<T, C> implements BlockLookup<T, C> {
    private final BlockApiLookup<T, C> lookup;

    public FabricBlockLookup(BlockApiLookup<T, C> lookup) {
        this.lookup = lookup;
    }

    /**
     * @return the Fabric lookup behind this one, for Fabric-only code.
     */
    public BlockApiLookup<T, C> lookup() {
        return lookup;
    }

    @Override
    public Identifier id() {
        return lookup.getId();
    }

    @Override
    public Class<T> type() {
        return lookup.apiClass();
    }

    @Override
    public @Nullable T find(Level level, BlockPos pos, C context) {
        return lookup.find(level, pos, context);
    }

    @Override
    public @Nullable T find(Level level, BlockPos pos, @Nullable BlockState state, @Nullable BlockEntity blockEntity,
        C context) {
        return lookup.find(level, pos, state, blockEntity, context);
    }

    @Override
    public <BE extends BlockEntity> void registerBlockEntity(Supplier<? extends BlockEntityType<BE>> type,
        Provider<? super BE, C, T> provider) {
        FabricRegistration.whenRegistered(type, () -> lookup.registerForBlockEntity(provider::get, type.get()));
    }

    @Override
    public BlockLookupCache<T> createCache(ServerLevel level, BlockPos pos, C context) {
        // No listener: nothing to register.
        return new FabricBlockLookupCache<>(BlockApiCache.create(lookup, level, pos), context, cached -> cached);
    }

    @Override
    public BlockLookupCache<T> createCache(ServerLevel level, BlockPos pos, C context, BooleanSupplier isValid,
        Runnable invalidationListener) {
        return FabricBlockLookupCache.withListener(BlockApiCache.create(lookup, level, pos), context, cached -> cached,
            isValid, invalidationListener);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof FabricBlockLookup<?, ?> other && other.lookup == lookup;
    }

    @Override
    public int hashCode() {
        return lookup.hashCode();
    }

    @Override
    public String toString() {
        return "FabricBlockLookup[" + lookup.getId() + "]";
    }
}
