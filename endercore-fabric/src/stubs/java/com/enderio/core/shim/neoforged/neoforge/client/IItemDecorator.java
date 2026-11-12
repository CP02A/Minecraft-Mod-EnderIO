package com.enderio.core.shim.neoforged.neoforge.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Fabric <b>compile stub</b> for NeoForge's {@code IItemDecorator}: endercore's {@code EnergyBarDecorator} and
 * {@code FluidBarDecorator} still implement it next to Ender IO's own {@code ItemDecorator} (same method). Nothing on
 * Fabric reads this interface; register decorators with {@code ClientServices.CLIENT.registerItemDecorator}.
 * Delete together with the baseline entries for those decorators.
 */
@Deprecated
@FunctionalInterface
public interface IItemDecorator {
    boolean render(GuiGraphicsExtractor guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset);
}
