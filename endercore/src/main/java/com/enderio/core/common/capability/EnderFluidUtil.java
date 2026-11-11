package com.enderio.core.common.capability;

import com.enderio.core.common.transfer.IFluidHandler;

public class EnderFluidUtil {
    /**
     * One bucket in millibuckets (NeoForge {@code FluidType.BUCKET_VOLUME}), for shared code.
     */
    public static final int BUCKET_VOLUME = 1000;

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
