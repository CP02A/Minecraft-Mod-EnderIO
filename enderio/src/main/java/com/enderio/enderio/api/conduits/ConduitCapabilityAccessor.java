package com.enderio.enderio.api.conduits;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.platform.BlockLookup;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Provides access to what neighbouring blocks expose. Lookups made through this accessor are cached and invalidated
 * by the conduit bundle, so connections are re-checked when the neighbour changes.
 * <p>
 * Ender IO's own API types and third-party ones go through {@link BlockLookup}s
 * ({@link com.enderio.core.platform.Services#LOOKUPS}). On NeoForge a lookup created with the same id, type and
 * context as a {@code BlockCapability} is that capability, so other mods' capabilities are reachable as e.g.
 * {@code Services.LOOKUPS.block(SomeCapabilities.X.name(), X.class)}. Items, fluids and energy use the typed
 * accessors, which map to each loader's transfer API.
 */
@ApiStatus.Experimental
public interface ConduitCapabilityAccessor {
    /**
     * Get the desired API object from a neighboring block.
     *
     * @param lookup the lookup for the desired API type.
     * @param neighborSide the side to query for a neighboring capability.
     * @param context the lookup context, e.g. the side of the neighbour being accessed.
     * @return the API object or null if it is not available.
     */
    @Nullable
    <T, C> T getCapability(BlockLookup<T, C> lookup, Direction neighborSide, @Nullable C context);

    /**
     * Get the desired API object from a neighboring block, accessed from the side facing this conduit.
     */
    @Nullable
    @ApiStatus.NonExtendable
    default <T> T getSidedCapability(BlockLookup<T, @Nullable Direction> lookup, Direction neighborSide) {
        return getCapability(lookup, neighborSide, neighborSide.getOpposite());
    }

    /**
     * @return the item handler of the neighbour in {@code neighborSide}, accessed from the side facing this conduit.
     */
    @Nullable
    @ApiStatus.AvailableSince("8.3.0")
    IItemHandler getItems(Direction neighborSide);

    /**
     * @return the fluid handler of the neighbour in {@code neighborSide}, accessed from the side facing this conduit.
     */
    @Nullable
    @ApiStatus.AvailableSince("8.3.0")
    IFluidHandler getFluids(Direction neighborSide);

    /**
     * @return the energy storage of the neighbour in {@code neighborSide}, accessed from the side facing this conduit.
     */
    @Nullable
    @ApiStatus.AvailableSince("8.3.0")
    IEnergyStorage getEnergy(Direction neighborSide);
}
