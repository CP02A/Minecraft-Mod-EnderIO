package com.enderio.core.common.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * A fluid handler backed by an item. The container may change as the handler is filled or drained (e.g. buckets).
 */
public interface IFluidHandlerItem extends IFluidHandler {
    ItemStack getContainer();
}
