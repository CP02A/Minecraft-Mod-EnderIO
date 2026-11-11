package com.enderio.core.common.transfer;

import com.enderio.core.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Looks up block transfer handlers as Ender IO's transfer interfaces. Shortcuts for
 * {@link Services#TRANSFER}{@code .find*}.
 */
public final class TransferCapabilities {
    private TransferCapabilities() {
    }

    @Nullable
    public static IItemHandler items(Level level, BlockPos pos, @Nullable Direction side) {
        return Services.TRANSFER.findItems(level, pos, side);
    }

    @Nullable
    public static IFluidHandler fluids(Level level, BlockPos pos, @Nullable Direction side) {
        return Services.TRANSFER.findFluids(level, pos, side);
    }

    @Nullable
    public static IEnergyStorage energy(Level level, BlockPos pos, @Nullable Direction side) {
        return Services.TRANSFER.findEnergy(level, pos, side);
    }
}
