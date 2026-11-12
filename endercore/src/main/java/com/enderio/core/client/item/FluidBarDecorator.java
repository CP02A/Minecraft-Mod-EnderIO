package com.enderio.core.client.item;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import com.enderio.core.common.transfer.ItemTransfer;
import com.enderio.core.platform.client.ItemDecorator;
import com.enderio.core.client.fluid.FluidClientUtil;

/**
 * Register with {@code ClientServices.CLIENT.registerItemDecorator(item, INSTANCE)}.
 */
public class FluidBarDecorator implements ItemDecorator {
    public static final FluidBarDecorator INSTANCE = new FluidBarDecorator();

    public static final int BAR_COLOR = 0xFFB168E4;

    @Override
    public boolean render(GuiGraphicsExtractor guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        var fluidHandler = ItemTransfer.fluid(stack);

        if (fluidHandler == null) {
            return false;
        }

        if (fluidHandler.getFluidInTank(0).getAmount() <= 0) {
            return false;
        }

        float fillRatio = 1.0F
                - (float) fluidHandler.getFluidInTank(0).getAmount() / (float) fluidHandler.getTankCapacity(0);
        int tintColor = FluidClientUtil.tint(fluidHandler.getFluidInTank(0).getFluid());
        if (tintColor == 0xFFFFFFFF || tintColor == 0xFFFFFF) {
            tintColor = BAR_COLOR;
        }

        ItemBarRenderer.renderBar(guiGraphics, fillRatio, xOffset, yOffset, 0, tintColor);
        return false;
    }
}
