package com.enderio.core.platform;

import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.jetbrains.annotations.Nullable;

/**
 * A data map registered with {@link PlatformDataMaps#register}.
 * <p>
 * NeoForge: a {@code DataMapType}. Fabric: values loaded by Ender IO's own reload listener from the same files.
 */
public interface EnderDataMap<R, T> {
    Identifier id();

    ResourceKey<Registry<R>> registry();

    /**
     * @return the value attached to {@code holder}, or null if it has none. On the client this is the synced value
     *         (null for server-only maps).
     */
    @Nullable
    T get(Holder<R> holder);

    /**
     * @param registry the registry of {@link #registry()} (e.g. {@code BuiltInRegistries.ITEM}).
     * @return every entry that has a value, with its value (tags resolved). Read-only.
     */
    Map<ResourceKey<R>, T> all(Registry<R> registry);
}
