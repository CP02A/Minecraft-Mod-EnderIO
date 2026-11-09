package com.enderio.core.client.item;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public class ItemBarRenderer {

    public static void renderBar(GuiGraphicsExtractor guiGraphics, float fillRatio, int xOffset, int yOffset, int blitOffset,
            int color) {
        int i = Math.round(13.0F - fillRatio * 13.0F);
        int x = xOffset + 2;
        int y = yOffset + 12;

        guiGraphics.fill(x, y, x + i, y + 1, color);
    }

}
