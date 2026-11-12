package com.enderio.core.platform.fabric;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.ItemLookup;
import com.enderio.core.platform.PlatformLookups;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.fabricmc.fabric.api.lookup.v1.item.ItemApiLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Ender IO's own API types as Fabric API lookups. {@code BlockApiLookup.get}/{@code ItemApiLookup.get} intern by
 * id, API class and context class, so creating the same lookup twice gives the same Fabric lookup.
 */
public final class FabricPlatformLookups implements PlatformLookups {
    @Override
    public <T> BlockLookup<T, @Nullable Direction> sidedBlock(Identifier id, Class<T> type) {
        return new FabricBlockLookup<>(BlockApiLookup.get(id, type, Direction.class));
    }

    @Override
    public <T> BlockLookup<T, @Nullable Void> block(Identifier id, Class<T> type) {
        return new FabricBlockLookup<>(BlockApiLookup.get(id, type, Void.class));
    }

    @Override
    public <T> ItemLookup<T, @Nullable Void> item(Identifier id, Class<T> type) {
        return new FabricItemLookup<>(ItemApiLookup.get(id, type, Void.class));
    }

    @Override
    public void invalidate(Level level, BlockPos pos) {
        // Fabric's BlockApiCache keeps its provider up to date on its own; what is missing is telling the caches'
        // listeners (code that derived state from a lookup result).
        if (level instanceof ServerLevel serverLevel) {
            FabricLookupInvalidation.invalidate(serverLevel, pos);
        }
    }
}
