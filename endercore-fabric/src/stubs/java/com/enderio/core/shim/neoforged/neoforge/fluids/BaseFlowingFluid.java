package com.enderio.core.shim.neoforged.neoforge.fluids;

import net.minecraft.world.level.material.FlowingFluid;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code BaseFlowingFluid}, only so the deprecated
 * {@code FluidDeferredRegister.Builder#customFluid} compiles unchanged. Its {@link Properties} cannot be created on
 * Fabric ({@code PlatformFluids.Registrar#nativeFluidProperties} throws), so no subclass is ever constructed. Use
 * {@code Builder#behaviour(FluidBehaviour)}. Not part of the shim allow-list
 * ({@code ShimAllowList.FABRIC_COMPILE_STUBS}); delete together with the bridge.
 */
@Deprecated
public abstract class BaseFlowingFluid extends FlowingFluid {
    protected BaseFlowingFluid(Properties properties) {
        throw new UnsupportedOperationException("NeoForge's BaseFlowingFluid does not exist on Fabric");
    }

    @Deprecated
    public static final class Properties {
        private Properties() {
            throw new UnsupportedOperationException();
        }
    }
}
