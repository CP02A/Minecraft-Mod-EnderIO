/**
 * Platform services: Ender IO's own interfaces for everything that differs between NeoForge and Fabric.
 * <p>
 * Shared code calls {@link com.enderio.core.platform.Services} (and
 * {@link com.enderio.core.platform.client.ClientServices} on the client). Each loader ships one implementation per
 * interface, found with {@link java.util.ServiceLoader}. See {@code docs/fabric-port-plan.md} for the plan and the
 * recipe for moving a call site onto these services.
 * <p>
 * This package may only use vanilla, Ender IO and shim-allow-listed NeoForge types (value types such as
 * {@code SimpleFluidContent}, {@code IPayloadContext}, and the {@code ModConfigSpec} passthrough).
 */
@javax.annotation.ParametersAreNonnullByDefault
package com.enderio.core.platform;
