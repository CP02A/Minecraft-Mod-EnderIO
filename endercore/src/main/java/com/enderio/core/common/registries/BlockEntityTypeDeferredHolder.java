package com.enderio.core.common.registries;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Holder created by {@link BlockEntityTypeDeferredRegister}. Capabilities and transfer exposures added through the
 * register's builder are registered with the platform services when the builder is built.
 */
public class BlockEntityTypeDeferredHolder<T extends BlockEntity> extends DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> {
    public BlockEntityTypeDeferredHolder(ResourceKey<? extends Registry<BlockEntityType<?>>> registryKey, Identifier valueName) {
        this(ResourceKey.create(registryKey, valueName));
    }

    protected BlockEntityTypeDeferredHolder(ResourceKey<BlockEntityType<?>> key) {
        super(key);
    }
}
