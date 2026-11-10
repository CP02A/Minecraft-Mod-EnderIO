package com.enderio.core.common.transfer;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Helpers for Ender IO's simulate/execute handlers, replacing NeoForge's removed {@code ItemHandlerHelper} and
 * {@code FluidUtil} transfer methods.
 */
public final class TransferHelpers {
    private TransferHelpers() {
    }

    /**
     * Insert a stack into the first slots that accept it.
     *
     * @return the remainder that could not be inserted.
     */
    public static ItemStack insertItem(IItemHandler destination, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return stack;
        }

        for (int i = 0; i < destination.getSlots(); i++) {
            stack = destination.insertItem(i, stack, simulate);
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }
        }

        return stack;
    }

    /**
     * Move fluid matching {@code resource} from {@code source} into {@code destination}.
     *
     * @return the fluid that was (or would be) moved.
     */
    public static FluidStack tryFluidTransfer(IFluidHandler destination, IFluidHandler source, FluidStack resource, boolean doTransfer) {
        FluidStack drainable = source.drain(resource, IFluidHandler.FluidAction.SIMULATE);
        return transfer(destination, source, drainable, doTransfer);
    }

    /**
     * Move up to {@code maxAmount} of any fluid from {@code source} into {@code destination}.
     *
     * @return the fluid that was (or would be) moved.
     */
    public static FluidStack tryFluidTransfer(IFluidHandler destination, IFluidHandler source, int maxAmount, boolean doTransfer) {
        FluidStack drainable = source.drain(maxAmount, IFluidHandler.FluidAction.SIMULATE);
        return transfer(destination, source, drainable, doTransfer);
    }

    private static FluidStack transfer(IFluidHandler destination, IFluidHandler source, FluidStack drainable, boolean doTransfer) {
        if (drainable.isEmpty()) {
            return FluidStack.EMPTY;
        }

        int fillable = destination.fill(drainable, IFluidHandler.FluidAction.SIMULATE);
        if (fillable <= 0) {
            return FluidStack.EMPTY;
        }

        FluidStack toMove = drainable.copyWithAmount(fillable);
        if (!doTransfer) {
            return toMove;
        }

        FluidStack drained = source.drain(toMove, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return FluidStack.EMPTY;
        }

        int filled = destination.fill(drained, IFluidHandler.FluidAction.EXECUTE);
        return drained.copyWithAmount(filled);
    }
}
