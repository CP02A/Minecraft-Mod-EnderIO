package com.enderio.enderio.platform.neoforge;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.neoforge.NeoForgeBlockLookup;
import com.enderio.enderio.api.conduits.ConduitCapabilityAccessor;
import com.enderio.enderio.api.conduits.ConduitType;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * Migration helpers for NeoForge-only conduit addons that still hold {@link BlockCapability} objects. The conduit
 * API ({@link ConduitType.Builder#exposeCapability}, {@code Conduit#proxyCapability},
 * {@link ConduitCapabilityAccessor}) takes {@link BlockLookup}s since the Fabric port; a lookup wrapping a capability
 * is equal to the lookup {@code Services.LOOKUPS} creates for the same id, type and context.
 * <p>
 * Code that can name the capability's id and type should prefer {@code Services.LOOKUPS.sidedBlock/block}, which
 * also works on Fabric.
 */
public final class NeoForgeConduitCapabilities {
    private NeoForgeConduitCapabilities() {
    }

    public static <T, C> BlockLookup<T, C> lookup(BlockCapability<T, C> capability) {
        return new NeoForgeBlockLookup<>(capability);
    }

    @Nullable
    public static <T, C> T getCapability(ConduitCapabilityAccessor accessor, BlockCapability<T, C> capability,
        Direction neighborSide, @Nullable C context) {
        return accessor.getCapability(lookup(capability), neighborSide, context);
    }

    @Nullable
    public static <T> T getSidedCapability(ConduitCapabilityAccessor accessor, BlockCapability<T, Direction> capability,
        Direction neighborSide) {
        return accessor.getCapability(lookup(capability), neighborSide, neighborSide.getOpposite());
    }
}
