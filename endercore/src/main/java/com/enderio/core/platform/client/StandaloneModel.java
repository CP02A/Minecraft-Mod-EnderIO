package com.enderio.core.platform.client;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * A model that is not part of a block state or item definition but is loaded and baked with them on every resource
 * reload. Create with {@link PlatformClient#standaloneBlockModelPart}/{@link PlatformClient#standaloneQuadCollection}
 * and register in {@link PlatformClient#onRegisterStandaloneModels}.
 *
 * @param <T> the baked type.
 */
public interface StandaloneModel<T> {
    /**
     * The model file, e.g. {@code enderio:block/conduit_core}.
     */
    Identifier modelId();

    /**
     * @return the baked model, or null if it was not registered in the last reload or failed to load.
     */
    @Nullable
    T get();

    @FunctionalInterface
    interface Registrar {
        void register(StandaloneModel<?> model);
    }
}
