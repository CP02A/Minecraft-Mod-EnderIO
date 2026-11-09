package com.enderio.core.client.fluid;

import com.enderio.core.common.registries.FluidDeferredRegister;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;

/**
 * Registers the fluid models (textures and tint) for fluids created by a {@link FluidDeferredRegister}.
 */
public final class FluidModelRegistration {
    private FluidModelRegistration() {
    }

    public static void register(RegisterFluidModelsEvent event, FluidDeferredRegister fluids) {
        for (var info : fluids.renderInfo()) {
            int tint = info.tintColor();
            var model = new FluidModel.Unbaked(new Material(info.stillTexture()), new Material(info.flowingTexture()), null,
                tint == 0xFFFFFFFF ? null : state -> tint);
            event.register(model, info.source(), info.flowing());
        }
    }
}
