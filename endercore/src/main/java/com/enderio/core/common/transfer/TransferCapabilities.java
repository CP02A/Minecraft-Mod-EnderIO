package com.enderio.core.common.transfer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/**
 * Looks up block transfer handlers as Ender IO's transfer interfaces.
 */
public final class TransferCapabilities {
    private TransferCapabilities() {
    }

    @Nullable
    public static IItemHandler items(Level level, BlockPos pos, @Nullable Direction side) {
        return TransferAdapters.wrapItems(level.getCapability(Capabilities.Item.BLOCK, pos, side));
    }

    @Nullable
    public static IFluidHandler fluids(Level level, BlockPos pos, @Nullable Direction side) {
        return TransferAdapters.wrapFluids(level.getCapability(Capabilities.Fluid.BLOCK, pos, side));
    }

    @Nullable
    public static IEnergyStorage energy(Level level, BlockPos pos, @Nullable Direction side) {
        return TransferAdapters.wrapEnergy(level.getCapability(Capabilities.Energy.BLOCK, pos, side));
    }
}
