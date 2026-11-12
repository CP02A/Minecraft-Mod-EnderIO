package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PlatformBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Fabric has no model data: render data is read when the chunk section is rebuilt, so there is nothing to request.
 */
public final class FabricPlatformBlockEntities implements PlatformBlockEntities {
    @Override
    public void requestModelDataUpdate(BlockEntity blockEntity) {
    }
}
