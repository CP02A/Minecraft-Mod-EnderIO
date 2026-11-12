package com.enderio.core.fabric.test;

import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.platform.fabric.transfer.FabricTransferAdapters;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Fabric storages count droplets (81 per millibucket); Ender IO handlers only see whole millibuckets. Fluids moved
 * through {@link FabricTransferAdapters#fromFluidStorage} must not lose or create partial millibuckets.
 */
public class FabricFluidRoundingTests {
    private static final long MB = FabricTransferAdapters.DROPLETS_PER_MB;

    @BeforeAll
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static SingleVariantStorage<FluidVariant> tank(long capacity, long amount) {
        var tank = new SingleVariantStorage<FluidVariant>() {
            @Override
            protected FluidVariant getBlankVariant() {
                return FluidVariant.blank();
            }

            @Override
            protected long getCapacity(FluidVariant variant) {
                return capacity;
            }
        };
        if (amount > 0) {
            tank.variant = FluidVariant.of(Fluids.WATER);
            tank.amount = amount;
        }

        return tank;
    }

    @Test
    public void drainingAPartialMillibucketLeavesItBehind() {
        // A water bottle is a third of a bucket: 333 mB and 27 droplets.
        var bottle = tank(FluidConstants.BOTTLE, FluidConstants.BOTTLE);
        IFluidHandler handler = FabricTransferAdapters.fromFluidStorage(bottle);

        FluidStack simulated = handler.drain(1000, IFluidHandler.FluidAction.SIMULATE);
        assertEquals(333, simulated.getAmount(), "simulated drain (mB)");
        assertEquals(FluidConstants.BOTTLE, bottle.amount, "a simulation changes nothing");

        FluidStack drained = handler.drain(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(333, drained.getAmount(), "drained (mB)");
        assertEquals(FluidConstants.BOTTLE - 333 * MB, bottle.amount, "the partial millibucket stays in the storage");
    }

    @Test
    public void fillingIntoPartialSpaceMovesWholeMillibuckets() {
        // Room for 1 mB and 50 droplets.
        var tank = tank(10 * MB, 9 * MB - 50);
        IFluidHandler handler = FabricTransferAdapters.fromFluidStorage(tank);

        assertEquals(1, handler.fill(new FluidStack(Fluids.WATER, 5), IFluidHandler.FluidAction.SIMULATE), "simulated fill");
        assertEquals(1, handler.fill(new FluidStack(Fluids.WATER, 5), IFluidHandler.FluidAction.EXECUTE), "filled (mB)");
        assertEquals(10 * MB - 50, tank.amount, "only the reported millibucket was added");
    }
}
