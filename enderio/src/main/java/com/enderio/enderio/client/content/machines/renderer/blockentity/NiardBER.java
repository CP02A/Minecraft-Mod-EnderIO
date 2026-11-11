package com.enderio.enderio.client.content.machines.renderer.blockentity;

import com.enderio.enderio.content.machines.niard.NiardBlockEntity;
import com.enderio.enderio.foundation.io.fluid.MachineFluidTank;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class NiardBER extends FluidContentsBER<NiardBlockEntity> {
    public NiardBER(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected MachineFluidTank getTank(NiardBlockEntity blockEntity) {
        return blockEntity.getFluidTank();
    }
}
