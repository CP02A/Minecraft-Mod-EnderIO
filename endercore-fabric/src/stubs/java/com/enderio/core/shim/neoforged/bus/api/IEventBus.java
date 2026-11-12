package com.enderio.core.shim.neoforged.bus.api;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code IEventBus}, only so the deprecated
 * {@code FluidDeferredRegister#register(IEventBus)} compiles unchanged. Fabric has no mod event bus and nothing can
 * provide one, so that method is never reached. Not part of the shim allow-list
 * ({@code ShimAllowList.FABRIC_COMPILE_STUBS}); delete together with the bridge.
 */
@Deprecated
public interface IEventBus {
}
