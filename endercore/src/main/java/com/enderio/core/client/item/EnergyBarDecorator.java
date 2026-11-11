package com.enderio.core.client.item;

import com.enderio.core.common.energy.ItemStackEnergy;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import com.enderio.core.platform.client.ItemDecorator;
import net.neoforged.neoforge.client.IItemDecorator;

/**
 * Register with {@code ClientServices.CLIENT.registerItemDecorator(item, INSTANCE)}. It also implements NeoForge's
 * {@link IItemDecorator} (deprecated use) for code that still registers decorators in {@code RegisterItemDecorationsEvent}
 * directly; drop that interface once nothing does.
 */
public class EnergyBarDecorator implements ItemDecorator, IItemDecorator {
    public static final EnergyBarDecorator INSTANCE = new EnergyBarDecorator();

    public static final int BAR_COLOR = 0xFF5CDBD5;

    @Override
    public boolean render(GuiGraphicsExtractor guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        // Hide bar if no energy to hold
        int maxEnergyStored = ItemStackEnergy.getMaxEnergyStored(stack);
        if (maxEnergyStored <= 0) {
            return false;
        }

        int energyStored = ItemStackEnergy.getEnergyStored(stack);

        // Determine fill ratio
        float fillRatio = energyStored / (float) maxEnergyStored;

        // Render the bar overlay
        ItemBarRenderer.renderBar(guiGraphics, fillRatio, xOffset, yOffset, 0, BAR_COLOR);
        return false;
    }
}
