package com.enderio.enderio.client.content.machines.gui.widget;

import net.minecraft.client.renderer.RenderPipelines;
import com.enderio.core.client.gui.widgets.EIOWidget;
import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.foundation.io.energy.ILargeMachineEnergyStorage;
import com.enderio.enderio.foundation.io.energy.IMachineEnergyStorage;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.resources.Identifier;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Supplier;

public class NewEnergyWidget extends EIOWidget {

    protected static final Identifier ENERGY_BAR_FILL_SPRITE = EnderIO.rl("widget/energy_bar_fill");

    private final Supplier<IMachineEnergyStorage> storageSupplier;

    public NewEnergyWidget(int x, int y, Supplier<IMachineEnergyStorage> storageSupplier) {
        super(x, y, 18, 52);
        this.storageSupplier = storageSupplier;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Don't bother if we have no energy capacity, protects from divide by zero's when there's no capacitor.
        IMachineEnergyStorage storage = storageSupplier.get();
        if (storage.getMaxEnergyStored() <= 0) {
            return;
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();

        // Avoid growing beyond 100%, see GH-1106.
        float filledVolume = Math.min(1.0f, (float)(getEnergyStored(storage) / (double) getMaxEnergyStored(storage)));
        int renderableHeight = (int)(filledVolume * height);
        int hiddenHeight = height - renderableHeight;

        guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, ENERGY_BAR_FILL_SPRITE, width, height, 0, hiddenHeight, x, y + hiddenHeight, width, renderableHeight);

        RenderSystem.disableDepthTest();

        renderToolTip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }

    public void renderToolTip(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        if (isHovered(mouseX, mouseY)) {
            Minecraft minecraft = Minecraft.getInstance();

            IMachineEnergyStorage storage = storageSupplier.get();

            NumberFormat fmt = NumberFormat.getInstance(Locale.ENGLISH);
            guiGraphics.setTooltipForNextFrame(minecraft.font, TooltipUtil.withArgs(EIOCommonLang.ENERGY_AMOUNT, fmt.format(getEnergyStored(storage)) + "/" + fmt.format(
               getMaxEnergyStored(storage))), mouseX, mouseY);
        }
    }

    private static long getEnergyStored(IMachineEnergyStorage storage) {
        if (storage instanceof ILargeMachineEnergyStorage largeStorage) {
            return largeStorage.getLargeEnergyStored();
        }

        return storage.getEnergyStored();
    }

    private static long getMaxEnergyStored(IMachineEnergyStorage storage) {
        if (storage instanceof ILargeMachineEnergyStorage largeStorage) {
            return largeStorage.getLargeMaxEnergyStored();
        }

        return storage.getMaxEnergyStored();
    }
}

