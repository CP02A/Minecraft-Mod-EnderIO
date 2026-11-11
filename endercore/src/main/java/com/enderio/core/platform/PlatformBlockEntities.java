package com.enderio.core.platform;

import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Loader behaviour behind the block entity hooks of {@code EnderBlockEntity}.
 * <p>
 * NeoForge calls the hooks ({@code onLoad}, {@code onChunkUnloaded}, {@code onDataPacket}, {@code handleUpdateTag})
 * through {@code IBlockEntityExtension}; on Fabric, the loader module calls them from Fabric API events and Ender IO
 * mixins. This service holds what the NeoForge defaults did, so shared code never calls an injected NeoForge
 * method directly.
 */
public interface PlatformBlockEntities {
    /**
     * Asks the client to refresh the model data of {@code blockEntity}. No-op on the server and on loaders without
     * model data (Fabric re-reads render data when the chunk section is rebuilt).
     */
    void requestModelDataUpdate(BlockEntity blockEntity);
}
