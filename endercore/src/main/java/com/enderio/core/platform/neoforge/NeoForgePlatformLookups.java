package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.ItemLookup;
import com.enderio.core.platform.PlatformLookups;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jetbrains.annotations.Nullable;

/**
 * Lookups are NeoForge capabilities. {@code BlockCapability.create*} and {@code ItemCapability.create*} intern by
 * name, type and context, so a lookup created here is the same capability as one created directly with the same
 * arguments (e.g. in {@code EnderIOCapabilities}).
 */
public final class NeoForgePlatformLookups implements PlatformLookups {
    @Override
    public <T> BlockLookup<T, @Nullable Direction> sidedBlock(Identifier id, Class<T> type) {
        return new NeoForgeBlockLookup<>(BlockCapability.createSided(id, type));
    }

    @Override
    public <T> BlockLookup<T, @Nullable Void> block(Identifier id, Class<T> type) {
        return new NeoForgeBlockLookup<>(BlockCapability.createVoid(id, type));
    }

    @Override
    public <T> ItemLookup<T, @Nullable Void> item(Identifier id, Class<T> type) {
        return new NeoForgeItemLookup<>(ItemCapability.createVoid(id, type));
    }

    @Override
    public void invalidate(Level level, BlockPos pos) {
        level.invalidateCapabilities(pos);
    }
}
