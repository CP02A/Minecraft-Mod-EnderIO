package com.enderio.core.platform;

/**
 * Implemented by block entities whose block state model needs render data from the block entity.
 * <p>
 * NeoForge: an Ender IO mixin implements {@code IBlockEntityExtension#getModelData} on the implementing classes and
 * wraps the result (see {@code NeoForgeModelData}); call {@code Services.BLOCK_ENTITIES.requestModelDataUpdate(this)}
 * when the data changes. Fabric: returned from {@code RenderDataBlockEntity#getRenderData}.
 */
public interface EnderModelDataProvider {
    /**
     * Called on the client main thread. The result must not change afterwards (build a new one instead).
     */
    EnderModelData getEnderModelData();
}
