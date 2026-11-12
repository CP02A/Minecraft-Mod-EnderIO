package com.enderio.core.shim.neoforged.neoforge.fluids;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code FluidType}, only so the deprecated
 * {@code FluidDeferredHolders#type()} compiles unchanged (it throws on Fabric). Fabric has no fluid types: use
 * {@code FluidDeferredHolders#definition()}/{@code descriptionId()}. Not part of the shim allow-list
 * ({@code ShimAllowList.FABRIC_COMPILE_STUBS}); delete together with the bridge.
 */
@Deprecated
public final class FluidType {
    private FluidType() {
        throw new UnsupportedOperationException("NeoForge fluid types do not exist on Fabric");
    }

    public String getDescriptionId() {
        throw new UnsupportedOperationException();
    }
}
