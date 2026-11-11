package com.enderio.enderio.client.content.machines.renderer.blockentity;

import com.enderio.enderio.content.storage.fluid_tank.FluidTankBlockEntity;
import com.enderio.enderio.foundation.io.fluid.MachineFluidTank;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class FluidTankBER extends FluidContentsBER<FluidTankBlockEntity> {
    public FluidTankBER(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected MachineFluidTank getTank(FluidTankBlockEntity blockEntity) {
        return blockEntity.getFluidTank();
    }
}
