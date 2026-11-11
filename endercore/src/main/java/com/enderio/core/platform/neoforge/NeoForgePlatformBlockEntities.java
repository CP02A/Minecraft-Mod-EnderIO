package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.PlatformBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Delegates to the {@code IBlockEntityExtension} defaults.
 */
public final class NeoForgePlatformBlockEntities implements PlatformBlockEntities {
    @Override
    public void requestModelDataUpdate(BlockEntity blockEntity) {
        blockEntity.requestModelDataUpdate();
    }
}
