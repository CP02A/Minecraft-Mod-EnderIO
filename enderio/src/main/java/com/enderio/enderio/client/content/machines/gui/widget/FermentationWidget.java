package com.enderio.enderio.client.content.machines.gui.widget;

import net.minecraft.util.ARGB;
import net.minecraft.client.renderer.RenderPipelines;
import com.enderio.core.client.gui.widgets.EIOWidget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import com.enderio.enderio.client.foundation.widgets.FluidGuiRendering;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.function.Supplier;

public class FermentationWidget extends EIOWidget {
    private final Supplier<Boolean> shouldShow;
    private final Supplier<FluidStack> first;
    private final Supplier<FluidStack> second;
    private final Supplier<Float> progress;

    public FermentationWidget(Supplier<Boolean> shouldShow, Supplier<FluidStack> first, Supplier<FluidStack> second, Supplier<Float> progress, int x, int y,
        int width,
        int height) {
        super(x, y, width, height);
        this.shouldShow = shouldShow;
        this.first = first;
        this.second = second;
        this.progress = progress;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {

        if (shouldShow.get() && !first.get().isEmpty()) {
            renderFluid(guiGraphics, first.get(), 1 - progress.get());
            renderFluid(guiGraphics, second.get(), progress.get());
        }

    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {}

    public void renderFluid(GuiGraphicsExtractor guiGraphics, FluidStack fluid, float opacity) {
        if (fluid.isEmpty()) {
            return;
        }
        FluidGuiRendering.drawStretched(guiGraphics, fluid, getX(), getY(), width, height, opacity);
    }
}
