package com.enderio.enderio.client.content.filters.fluid;

import net.minecraft.util.ARGB;
import net.minecraft.client.renderer.RenderPipelines;
import com.enderio.core.client.gui.tooltip.AbstractClientSlotListTooltip;
import com.enderio.enderio.content.filters.fluid.EnderFluidFilter;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import com.enderio.enderio.client.foundation.widgets.FluidGuiRendering;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

public class ClientEnderFluidFilterTooltip extends AbstractClientSlotListTooltip {

    private final EnderFluidFilter filter;

    public ClientEnderFluidFilterTooltip(EnderFluidFilter filter) {
        super();
        this.filter = filter;
    }

    protected List<FluidStack> fluidStacksToDisplay() {
        return filter.matches().stream()
            .filter(fluidStack -> !fluidStack.isEmpty())
            .toList();
    }

    @Override
    protected int slotCount() {
        return fluidStacksToDisplay().size();
    }

    @Override
    protected void renderSlotContent(int x, int y, int slotIndex, GuiGraphicsExtractor guiGraphics, Font font) {
        var fluidStack = fluidStacksToDisplay().get(slotIndex);
        FluidGuiRendering.drawStretched(guiGraphics, fluidStack, x + 1, y + 1, 16, 16);
    }
}
