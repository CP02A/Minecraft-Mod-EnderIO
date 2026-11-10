package com.enderio.enderio.content.glass;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class FusedQuartzBlockItem extends BlockItem {
    private final FusedQuartzBlock block;

    public FusedQuartzBlockItem(FusedQuartzBlock block, Properties properties) {
        super(block, properties);
        this.block = block;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        block.appendHoverText(stack, context, display, tooltip, flag);
    }
}
