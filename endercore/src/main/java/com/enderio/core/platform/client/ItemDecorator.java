package com.enderio.core.platform.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Draws extra overlays (bars, icons) on an item stack in GUIs, after the vanilla decorations. Registered with
 * {@link PlatformClient#registerItemDecorator}.
 * <p>
 * NeoForge: an {@code IItemDecorator}. Fabric: an Ender IO mixin into the item decoration rendering.
 * Same signature as NeoForge's {@code IItemDecorator#render}, so one class can implement both while code migrates.
 */
@FunctionalInterface
public interface ItemDecorator {
    /**
     * @return true if the render state was changed and must be reset (NeoForge semantics); usually false.
     */
    boolean render(GuiGraphicsExtractor guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset);
}
