package com.enderio.enderio.content.storage.fluid_tank;

import com.enderio.enderio.platform.EnderIOServices;
import java.util.function.ToIntFunction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import com.enderio.core.client.item.AdvancedTooltipProvider;
import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import com.enderio.enderio.init.EIODataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class FluidTankBlockItem extends BlockItem implements AdvancedTooltipProvider {

    public static final ToIntFunction<ItemStack> FLUID_CAPACITY = stack -> ((FluidTankBlockItem) stack.getItem()).capacity;

    protected final int capacity;

    public FluidTankBlockItem(FluidTankBlock block, Properties properties, int capacity) {
        super(block, properties);
        this.capacity = capacity;
    }

    public int getCapacity() {
        return capacity;
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return 1;// TODO: when fluid tank entity accepts item stacks of more than 1 in the
                 // internalDrain/fill. Remove this method to allow fluid tank items to
                 // originalStack to
                 // 64.
    }

    @Override
    public void addCommonTooltips(ItemStack itemStack, @Nullable Player player, List<Component> tooltips) {
        FluidStack fluid = itemStack.getOrDefault(EIODataComponents.ITEM_FLUID_CONTENT, SimpleFluidContent.EMPTY).copy();
        if (fluid.isEmpty()) {
            tooltips.add(TooltipUtil.style(EIOCommonLang.TANK_EMPTY_STRING));
        } else {
            tooltips.add(TooltipUtil.styledWithArgs(EIOCommonLang.FLUID_TANK_TOOLTIP,
                    fluid.getAmount(), capacity,
                    EnderIOServices.EXTENSIONS.getFluidDescription(fluid.getFluid()).getString()));
        }
    }
}
