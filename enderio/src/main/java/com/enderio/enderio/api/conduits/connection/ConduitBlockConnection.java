package com.enderio.enderio.api.conduits.connection;

import com.enderio.enderio.api.conduits.connection.config.ConnectionConfig;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfigType;
import com.enderio.enderio.api.conduits.network.node.ConduitNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.platform.BlockLookup;
import com.enderio.core.common.transfer.IItemHandlerModifiable;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a connection between a node and a block.
 *
 * @param node           The node that is connected to the block.
 * @param connectionSide The direction of the connection from the node.
 */
@ApiStatus.AvailableSince("8.0.0")
@ApiStatus.Experimental
public record ConduitBlockConnection(ConduitNode node, Direction connectionSide) {

    /**
     * @return the position of the connected block.
     */
    public BlockPos connectedBlockPos() {
        return node.pos().relative(connectionSide);
    }

    /**
     * Get the desired API object from the connected block.
     *
     * @param lookup the lookup for the desired API type.
     * @return the API object or null if it is not available.
     */
    @Nullable
    public <T, C> T getCapability(BlockLookup<T, C> lookup, @Nullable C context) {
        return node.getCapability(lookup, connectionSide, context);
    }

    /**
     * Get the desired API object from the connected block, accessed from the side facing the conduit.
     *
     * @param lookup the lookup for the desired API type.
     * @return the API object or null if it is not available.
     */
    @Nullable
    public <T> T getSidedCapability(BlockLookup<T, @Nullable Direction> lookup) {
        return getCapability(lookup, connectionSide.getOpposite());
    }

    /**
     * @return the connected block's item handler, accessed from the side facing the conduit.
     */
    @Nullable
    @ApiStatus.AvailableSince("8.3.0")
    public IItemHandler getItems() {
        return node.getItems(connectionSide);
    }

    /**
     * @return the connected block's fluid handler, accessed from the side facing the conduit.
     */
    @Nullable
    @ApiStatus.AvailableSince("8.3.0")
    public IFluidHandler getFluids() {
        return node.getFluids(connectionSide);
    }

    /**
     * @return the connected block's energy storage, accessed from the side facing the conduit.
     */
    @Nullable
    @ApiStatus.AvailableSince("8.3.0")
    public IEnergyStorage getEnergy() {
        return node.getEnergy(connectionSide);
    }

    /**
     * @return the configuration for this connection, untyped.
     */
    public ConnectionConfig connectionConfig() {
        return node.getConnectionConfig(connectionSide);
    }

    /**
     * @param type the type of configuration to get.
     * @return the configuration for this connection.
     * @throws IllegalStateException if the type requested does not match the stored type.
     */
    public <T extends ConnectionConfig> T connectionConfig(ConnectionConfigType<T> type) {
        return node.getConnectionConfig(connectionSide, type);
    }

    /**
     * @return the inventory for this conduit connection.
     */
    public IItemHandlerModifiable inventory() {
        return node.getInventory(connectionSide);
    }
}
