package com.enderio.enderio.content.conduits.network;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.platform.BlockLookup;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.connection.ConnectionStatus;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfig;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfigType;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import com.enderio.core.common.transfer.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

// Interface for attaching a node to the level.
// Added so that we can perform tests on ConduitNode and ConduitNetwork.
public interface IConduitNodeAttachment {
    boolean hasLevel();

    @Nullable
    Level getLevel();

    void markNodesDirty();

    @Nullable
    <T, C> T getCapability(Holder<Conduit<?, ?>> conduit, BlockLookup<T, C> lookup, Direction neighborSide, @Nullable C context);

    // The typed lookups query the neighbour from the side facing the bundle.
    @Nullable
    IItemHandler getItems(Holder<Conduit<?, ?>> conduit, Direction neighborSide);

    @Nullable
    IFluidHandler getFluids(Holder<Conduit<?, ?>> conduit, Direction neighborSide);

    @Nullable
    IEnergyStorage getEnergy(Holder<Conduit<?, ?>> conduit, Direction neighborSide);

    boolean hasRedstoneSignal(@Nullable DyeColor signalColor);

    ConnectionStatus getConnectionStatus(Holder<Conduit<?, ?>> conduit, Direction side);

    ConnectionConfig getConnectionConfig(Holder<Conduit<?, ?>> conduit, Direction side);

    void setConnectionConfig(Holder<Conduit<?, ?>> conduit, Direction side, ConnectionConfig config);

    @Nullable
    IItemHandlerModifiable getConnectionInventory(Holder<Conduit<?, ?>> conduit, Direction side);
}
