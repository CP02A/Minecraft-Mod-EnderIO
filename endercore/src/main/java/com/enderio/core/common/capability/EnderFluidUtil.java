package com.enderio.core.common.capability;

import com.enderio.core.common.transfer.IFluidHandler;

public class EnderFluidUtil {
    public static boolean isEmpty(IFluidHandler fluidHandler) {
        for (int i = 0; i < fluidHandler.getTanks(); i++) {
            if (!fluidHandler.getFluidInTank(i).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    public static boolean isFull(IFluidHandler fluidHandler) {
        for (int i = 0; i < fluidHandler.getTanks(); i++) {
            if (fluidHandler.getFluidInTank(i).getAmount() < fluidHandler.getTankCapacity(i)) {
                return false;
            }
        }

        return true;
    }
}
