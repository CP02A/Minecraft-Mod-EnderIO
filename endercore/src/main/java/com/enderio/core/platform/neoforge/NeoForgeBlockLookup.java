package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.BlockLookupCache;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * A {@link BlockLookup} backed by a {@link BlockCapability}. Registrations are queued and replayed in
 * {@code RegisterCapabilitiesEvent} (see {@link NeoForgeModBusHooks}).
 */
public final class NeoForgeBlockLookup<T, C> implements BlockLookup<T, C> {
    private final BlockCapability<T, C> capability;

    public NeoForgeBlockLookup(BlockCapability<T, C> capability) {
        this.capability = capability;
    }

    /**
     * @return the NeoForge capability behind this lookup, for NeoForge-only code.
     */
    public BlockCapability<T, C> capability() {
        return capability;
    }

    @Override
    public Identifier id() {
        return capability.name();
    }

    @Override
    public Class<T> type() {
        return capability.typeClass();
    }

    @Override
    public @Nullable T find(Level level, BlockPos pos, C context) {
        return level.getCapability(capability, pos, context);
    }

    @Override
    public @Nullable T find(Level level, BlockPos pos, @Nullable BlockState state, @Nullable BlockEntity blockEntity,
        C context) {
        return level.getCapability(capability, pos, state, blockEntity, context);
    }

    @Override
    public <BE extends BlockEntity> void registerBlockEntity(Supplier<? extends BlockEntityType<BE>> type,
        Provider<? super BE, C, T> provider) {
        NeoForgePlatformTransfer.CAPABILITIES.add(event -> event.registerBlockEntity(capability, type.get(), provider::get));
    }

    @Override
    public BlockLookupCache<T> createCache(ServerLevel level, BlockPos pos, C context, BooleanSupplier isValid,
        Runnable invalidationListener) {
        return NeoForgeBlockLookupCache.of(
            BlockCapabilityCache.create(capability, level, pos, context, isValid, invalidationListener));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof NeoForgeBlockLookup<?, ?> other && other.capability == capability;
    }

    @Override
    public int hashCode() {
        return capability.hashCode();
    }

    @Override
    public String toString() {
        return "NeoForgeBlockLookup[" + capability.name() + "]";
    }
}
