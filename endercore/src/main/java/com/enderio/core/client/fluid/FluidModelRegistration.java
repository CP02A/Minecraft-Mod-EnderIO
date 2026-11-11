package com.enderio.core.client.fluid;

import com.enderio.core.common.registries.FluidDeferredRegister;
import com.enderio.core.platform.client.ClientServices;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;

/**
 * Registers the fluid models (textures and tint) for fluids created by a {@link FluidDeferredRegister}.
 */
public final class FluidModelRegistration {
    private FluidModelRegistration() {
    }

    /**
     * Registers the models through {@link ClientServices#CLIENT}. Call from client-only code during mod construction.
     */
    public static void register(FluidDeferredRegister fluids) {
        for (var info : fluids.renderInfo()) {
            ClientServices.CLIENT.registerFluidModel(model(info), info.source(), info.flowing());
        }
    }

    /**
     * @deprecated NeoForge-only. Use {@link #register(FluidDeferredRegister)}.
     */
    @Deprecated
    public static void register(RegisterFluidModelsEvent event, FluidDeferredRegister fluids) {
        for (var info : fluids.renderInfo()) {
            event.register(model(info), info.source(), info.flowing());
        }
    }

    private static FluidModel.Unbaked model(FluidDeferredRegister.FluidRenderInfo info) {
        int tint = info.tintColor();
        return new FluidModel.Unbaked(new Material(info.stillTexture()), new Material(info.flowingTexture()), null,
            tint == 0xFFFFFFFF ? null : state -> tint);
    }
}
