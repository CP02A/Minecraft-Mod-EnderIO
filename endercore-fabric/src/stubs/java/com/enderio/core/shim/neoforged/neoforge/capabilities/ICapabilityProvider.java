package com.enderio.core.shim.neoforged.neoforge.capabilities;

import org.jetbrains.annotations.Nullable;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code ICapabilityProvider}; see {@link BlockCapability}.
 */
@Deprecated
@FunctionalInterface
public interface ICapabilityProvider<O, C, T> {
    @Nullable
    T getCapability(O object, C context);
}
