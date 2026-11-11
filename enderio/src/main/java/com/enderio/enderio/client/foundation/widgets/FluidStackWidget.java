package com.enderio.enderio.client.foundation.widgets;

import net.minecraft.util.ARGB;
import net.minecraft.client.renderer.RenderPipelines;
import com.enderio.core.client.gui.widgets.EIOWidget;
import com.enderio.enderio.content.machines.MachinesLang;
import com.enderio.enderio.foundation.fluid.FluidStorageInfo;
import com.enderio.enderio.foundation.io.fluid.MachineFluidTank;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public class FluidStackWidget extends EIOWidget {

    private final Supplier<FluidStorageInfo> fluidStorageSupplier;

    public static FluidStackWidget legacy(int x, int y, int width, int height,
            Supplier<MachineFluidTank> fluidTankSupplier) {
        return new FluidStackWidget(x, y, width, height, () -> FluidStorageInfo.of(fluidTankSupplier.get()));
    }

    public FluidStackWidget(int x, int y, int width, int height, Supplier<FluidStorageInfo> fluidStorageSupplier) {
        super(x, y, width, height);
        this.fluidStorageSupplier = fluidStorageSupplier;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        FluidStorageInfo fluidTank = fluidStorageSupplier.get();
        if (!fluidTank.contents().isEmpty()) {
            FluidStack fluidStack = fluidTank.contents();
            int stored = fluidStack.getAmount();
            float capacity = fluidTank.capacity();
            // Avoid growing beyond 100%, see GH-1106.
            float filledVolume = Math.min(1.0f, stored / capacity);
            int renderableHeight = (int) (filledVolume * height);
            FluidGuiRendering.drawTiled(guiGraphics, fluidStack, getX(), getY(), width, height, renderableHeight);
        }

        renderToolTip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {

    }

    public void renderToolTip(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        if (isHovered(mouseX, mouseY)) {
            Minecraft minecraft = Minecraft.getInstance();

            var storage = fluidStorageSupplier.get();

            if (storage.contents().isEmpty()) {
                guiGraphics.setComponentTooltipForNextFrame(minecraft.font, List.of(MachinesLang.GUI_NO_FLUID), mouseX,
                        mouseY);
            } else {
                guiGraphics.setTooltipForNextFrame(minecraft.font, Arrays.asList(storage.contents().getDisplayName().getVisualOrderText(),
                                Component.literal(storage.contents().getAmount() + "mB").getVisualOrderText()), mouseX, mouseY);
            }

        }
    }
}
