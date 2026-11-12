package com.enderio.core.client.item;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

public class ItemBarRenderer {

    /**
     * Draws a one pixel high bar over an item slot, like 1.21.1 did with blending off: the colour is always drawn
     * opaque (plain RGB colours such as fluid tints would otherwise have alpha 0 and not show).
     */
    public static void renderBar(GuiGraphicsExtractor guiGraphics, float fillRatio, int xOffset, int yOffset, int blitOffset,
            int color) {
        int i = Math.round(13.0F - fillRatio * 13.0F);
        int x = xOffset + 2;
        int y = yOffset + 12;

        guiGraphics.fill(x, y, x + i, y + 1, ARGB.opaque(color));
    }

}
