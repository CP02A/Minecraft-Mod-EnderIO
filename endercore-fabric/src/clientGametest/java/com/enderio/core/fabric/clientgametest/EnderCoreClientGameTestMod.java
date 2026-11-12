package com.enderio.core.fabric.clientgametest;

import com.enderio.core.client.fluid.FluidModelRegistration;
import com.enderio.core.fabric.gametest.EnderCoreGameTestMod;
import net.fabricmc.api.ClientModInitializer;

/**
 * Client registrations for the test content, made through the shared endercore client code, i.e. through
 * {@code ClientServices.CLIENT} (the Fabric implementation under test).
 */
public final class EnderCoreClientGameTestMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Fluid model (textures + tint) of TEST_FLUID: ClientServices.CLIENT.registerFluidModel -> FluidRenderingRegistry.
        FluidModelRegistration.register(EnderCoreGameTestMod.FLUIDS);
    }
}
