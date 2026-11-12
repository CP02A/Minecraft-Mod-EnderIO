package com.enderio.core.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * Creates custom static registries.
 */
public interface PlatformRegistries {
    /**
     * Creates a registry for {@code key}. Call from a static initializer during mod construction.
     * <p>
     * NeoForge: {@code new RegistryBuilder<>(key).sync(sync).create()}; the loader entry point still registers it in
     * {@code NewRegistryEvent}. Fabric: {@code FabricRegistryBuilder.createSimple(key)} with
     * {@code RegistryAttribute.SYNCED} when {@code sync}, then {@code buildAndRegister()}.
     *
     * @param sync whether the registry's ids are synced to clients.
     */
    <T> Registry<T> createRegistry(ResourceKey<Registry<T>> key, boolean sync);
}
