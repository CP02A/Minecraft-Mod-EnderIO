package com.enderio.enderio.client.foundation.widgets;

import com.enderio.core.client.fluid.FluidClientUtil;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Draws fluid sprites in GUIs. Since 26.x the GUI has no global shader colour, so the fluid tint is passed to every
 * blit and the sprite is read from the baked fluid model.
 */
public final class FluidGuiRendering {
    private FluidGuiRendering() {
    }

    /**
     * Fill the area with the still fluid sprite, stretched to fit.
     */
    public static void drawStretched(GuiGraphicsExtractor graphics, FluidStack stack, int x, int y, int width,
            int height) {
        if (stack.isEmpty()) {
            return;
        }

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FluidClientUtil.stillSprite(stack.getFluid()), x, y, width,
                height, FluidClientUtil.tint(stack));
    }

    /**
     * Fill the area with the still fluid sprite, stretched to fit, with the tint alpha scaled by {@code opacity}.
     */
    public static void drawStretched(GuiGraphicsExtractor graphics, FluidStack stack, int x, int y, int width,
            int height, float opacity) {
        if (stack.isEmpty()) {
            return;
        }

        int tint = FluidClientUtil.tint(stack);
        int color = ARGB.color(Math.round(ARGB.alpha(tint) * Math.clamp(opacity, 0f, 1f)), tint);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FluidClientUtil.stillSprite(stack.getFluid()), x, y, width,
                height, color);
    }

    /**
     * Tile the still fluid sprite (16x16 pixels per tile) from the bottom of the area up to {@code fillHeight}.
     */
    public static void drawTiled(GuiGraphicsExtractor graphics, FluidStack stack, int x, int y, int width, int height,
            int fillHeight) {
        if (stack.isEmpty() || fillHeight <= 0) {
            return;
        }

        TextureAtlasSprite sprite = FluidClientUtil.stillSprite(stack.getFluid());
        int color = FluidClientUtil.tint(stack);
        fillHeight = Math.min(fillHeight, height);

        int bottom = y + height;
        for (int drawn = 0; drawn < fillHeight; drawn += 16) {
            int tileHeight = Math.min(16, fillHeight - drawn);
            int tileY = bottom - drawn - tileHeight;
            for (int dx = 0; dx < width; dx += 16) {
                int tileWidth = Math.min(16, width - dx);
                blitSpriteRegion(graphics, sprite, x + dx, tileY, 0, 16 - tileHeight, tileWidth, tileHeight, color);
            }
        }
    }

    /**
     * Blit part of an atlas sprite. {@code u}/{@code v} are pixel offsets inside the sprite, assuming 16 pixels per
     * sprite side.
     */
    public static void blitSpriteRegion(GuiGraphicsExtractor graphics, TextureAtlasSprite sprite, int x, int y, int u,
            int v, int width, int height, int color) {
        float atlasWidth = sprite.contents().width() / (sprite.getU1() - sprite.getU0());
        float atlasHeight = sprite.contents().height() / (sprite.getV1() - sprite.getV0());
        float pixelScaleU = sprite.contents().width() / 16f;
        float pixelScaleV = sprite.contents().height() / 16f;

        graphics.blit(RenderPipelines.GUI_TEXTURED, sprite.atlasLocation(), x, y,
                sprite.getU0() * atlasWidth + u * pixelScaleU, sprite.getV0() * atlasHeight + v * pixelScaleV, width,
                height, (int) (width * pixelScaleU), (int) (height * pixelScaleV), (int) atlasWidth, (int) atlasHeight,
                color);
    }
}
