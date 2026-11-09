package com.enderio.core.common.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * A slotted item inventory with simulate/execute semantics.
 */
public interface IItemHandler {
    int getSlots();

    /**
     * @return the stack in the slot. Callers must not modify the returned stack.
     */
    ItemStack getStackInSlot(int slot);

    /**
     * @return the remainder that could not be inserted, or {@link ItemStack#EMPTY} if everything was inserted.
     */
    ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

    /**
     * @return the extracted stack, or {@link ItemStack#EMPTY} if nothing could be extracted.
     */
    ItemStack extractItem(int slot, int amount, boolean simulate);

    int getSlotLimit(int slot);

    boolean isItemValid(int slot, ItemStack stack);
}
