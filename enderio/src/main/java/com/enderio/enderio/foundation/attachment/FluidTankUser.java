package com.enderio.enderio.foundation.attachment;

import com.enderio.core.platform.PlatformTransfer;
import com.enderio.core.platform.Exposed;
import com.enderio.enderio.foundation.MachineNBTKeys;
import com.enderio.enderio.foundation.io.fluid.MachineFluidHandler;
import com.enderio.enderio.foundation.io.fluid.MachineTankLayout;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.enderio.core.common.transfer.IFluidHandler;

public interface FluidTankUser {

    MachineTankLayout getTankLayout();

    MachineFluidHandler getFluidHandler();

    MachineFluidHandler createFluidHandler();

    default void saveTank(HolderLookup.Provider lookupProvider, CompoundTag tag) {
        tag.put(MachineNBTKeys.FLUIDS, getFluidHandler().serializeNBT(lookupProvider));
    }

    default void loadTank(HolderLookup.Provider lookupProvider, CompoundTag tag) {
        getFluidHandler().deserializeNBT(lookupProvider, tag.getCompoundOrEmpty(MachineNBTKeys.FLUIDS));
    }

    PlatformTransfer.SidedExposure<BlockEntity, IFluidHandler> FLUID_HANDLER_PROVIDER = (be, side) -> {
        if (be instanceof FluidTankUser user) {
            var handler = user.getFluidHandler();
            return Exposed.ofNullable(handler.getForSide(side), handler);
        }
        return null;
    };
}
