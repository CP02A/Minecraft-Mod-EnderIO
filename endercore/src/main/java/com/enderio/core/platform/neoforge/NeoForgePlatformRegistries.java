package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.PlatformRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.RegistryBuilder;

public final class NeoForgePlatformRegistries implements PlatformRegistries {
    @Override
    public <T> Registry<T> createRegistry(ResourceKey<Registry<T>> key, boolean sync) {
        return new RegistryBuilder<>(key).sync(sync).create();
    }
}
