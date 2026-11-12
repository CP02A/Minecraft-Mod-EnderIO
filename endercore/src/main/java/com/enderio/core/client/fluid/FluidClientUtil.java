package com.enderio.core.client.fluid;

import com.enderio.core.platform.client.ClientServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Client-side fluid appearance: sprites and tint, read from the fluid's baked {@link FluidModel} (the tint through
 * {@code ClientServices.CLIENT.fluidTint}, as the loaders store it differently).
 * Replaces the removed {@code IClientFluidTypeExtensions} texture and tint getters.
 */
public final class FluidClientUtil {
    private FluidClientUtil() {
    }

    public static FluidModel model(Fluid fluid) {
        return Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
    }

    public static TextureAtlasSprite stillSprite(Fluid fluid) {
        return model(fluid).stillMaterial().sprite();
    }

    public static TextureAtlasSprite flowingSprite(Fluid fluid) {
        return model(fluid).flowingMaterial().sprite();
    }

    /**
     * @return the ARGB tint of the fluid, or opaque white if it is untinted.
     */
    public static int tint(FluidStack stack) {
        if (stack.isEmpty()) {
            return 0xFFFFFFFF;
        }

        var tint = ClientServices.CLIENT.fluidTint(stack);
        return tint.isPresent() ? withAlpha(tint.getAsInt()) : 0xFFFFFFFF;
    }

    /**
     * @return the ARGB tint of the fluid, or opaque white if it is untinted.
     */
    public static int tint(Fluid fluid) {
        var tint = ClientServices.CLIENT.fluidTint(fluid);
        return tint.isPresent() ? withAlpha(tint.getAsInt()) : 0xFFFFFFFF;
    }

    private static int withAlpha(int color) {
        // Tint sources may return plain RGB.
        return ARGB.alpha(color) == 0 ? ARGB.opaque(color) : color;
    }
}
