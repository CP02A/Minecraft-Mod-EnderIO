package com.enderio.enderio.client.content.glass;

import net.minecraft.client.renderer.RenderPipelines;
import com.enderio.enderio.client.foundation.icon.EIOEnumIcons;
import com.enderio.enderio.content.glass.FusedQuartzBlock;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import com.enderio.core.platform.client.ItemDecorator;

public class GlassIconDecorator implements ItemDecorator {
    public static final GlassIconDecorator INSTANCE = new GlassIconDecorator();

    @Override
    public boolean render(GuiGraphicsExtractor guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        if (stack.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock() instanceof FusedQuartzBlock block) {
                guiGraphics.pose().pushMatrix();
                guiGraphics.pose().translate(xOffset, yOffset);

                Identifier collisionSprite = EIOEnumIcons.GLASS_COLLISION_PREDICATE.get(block.getCollisionPredicate());
                if (collisionSprite != null) {
                    guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, collisionSprite, 0, 0, 16, 16);
                }
                
                Identifier lightingSprite = EIOEnumIcons.GLASS_LIGHTING.get(block.getGlassLighting());
                if (lightingSprite != null) {
                    guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, lightingSprite, 0, 0, 16, 16);
                }

                guiGraphics.pose().popMatrix();

                // 1.21.1 drew the icons at z 199, under the stack count (z 200). 26.x has no z: the decorator runs after
                // the count, and the GUI render state lifts an element above earlier text it overlaps, so the
                // "blocking" lighting icon (a shadow over the right half) covered the count. Draw it again on top,
                // as vanilla does (GuiGraphicsExtractor#itemCount).
                if (lightingSprite != null && stack.getCount() != 1) {
                    String amount = String.valueOf(stack.getCount());
                    guiGraphics.text(font, amount, xOffset + 19 - 2 - font.width(amount), yOffset + 6 + 3, -1, true);
                }
                return true;
            }
        }

        return false;
    }
}
