package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PlatformRegistries;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * Custom registries are registered in {@code BuiltInRegistries.REGISTRY} right away, so the shim
 * {@code DeferredRegister} finds them by key.
 */
public final class FabricPlatformRegistries implements PlatformRegistries {
    @Override
    public <T> Registry<T> createRegistry(ResourceKey<Registry<T>> key, boolean sync) {
        var builder = FabricRegistryBuilder.create(key);
        if (sync) {
            builder.attribute(RegistryAttribute.SYNCED);
        }

        return builder.buildAndRegister();
    }
}
