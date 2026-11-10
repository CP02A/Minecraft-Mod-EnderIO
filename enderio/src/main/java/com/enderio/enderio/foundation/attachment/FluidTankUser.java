package com.enderio.enderio.foundation.attachment;

import com.enderio.enderio.foundation.MachineNBTKeys;
import com.enderio.enderio.foundation.io.fluid.MachineFluidHandler;
import com.enderio.enderio.foundation.io.fluid.MachineTankLayout;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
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

    ICapabilityProvider<BlockEntity, Direction, IFluidHandler> FLUID_HANDLER_PROVIDER = (be, side) -> {
        if (be instanceof FluidTankUser user) {
            return user.getFluidHandler().getForSide(side);
        }
        return null;
    };
}
