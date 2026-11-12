package com.enderio.core.shim.neoforged.neoforge.client.event;

import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.world.level.material.Fluid;

import java.util.function.Supplier;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code RegisterFluidModelsEvent}, only so the deprecated
 * {@code FluidModelRegistration.register(RegisterFluidModelsEvent, FluidDeferredRegister)} compiles unchanged. Fabric
 * never fires it; use {@code FluidModelRegistration.register(FluidDeferredRegister)}. Not part of the shim allow-list
 * ({@code ShimAllowList.FABRIC_COMPILE_STUBS}); delete together with the bridge.
 */
@Deprecated
public final class RegisterFluidModelsEvent {
    private RegisterFluidModelsEvent() {
        throw new UnsupportedOperationException("NeoForge client events do not exist on Fabric");
    }

    public void register(FluidModel.Unbaked model, Supplier<? extends Fluid> source,
        Supplier<? extends Fluid> flowing) {
        throw new UnsupportedOperationException();
    }
}
