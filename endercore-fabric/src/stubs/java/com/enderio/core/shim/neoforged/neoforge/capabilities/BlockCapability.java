package com.enderio.core.shim.neoforged.neoforge.capabilities;

import net.minecraft.resources.Identifier;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code BlockCapability}, only so endercore's deprecated NeoForge bridges
 * ({@code EnderBlockEntity#getSelfCapability}, {@code BlockEntityTypeDeferredRegister.Builder#capability}) compile
 * unchanged. It cannot be created on Fabric, so code paths that need one never run. Not part of the shim allow-list
 * ({@code ShimAllowList.FABRIC_COMPILE_STUBS}); delete together with the bridges.
 */
@Deprecated
public final class BlockCapability<T, C> {
    private BlockCapability() {
        throw new UnsupportedOperationException("NeoForge capabilities do not exist on Fabric");
    }

    public Identifier name() {
        throw new UnsupportedOperationException();
    }

    public Class<T> typeClass() {
        throw new UnsupportedOperationException();
    }
}
