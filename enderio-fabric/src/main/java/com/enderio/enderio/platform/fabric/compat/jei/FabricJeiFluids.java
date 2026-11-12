package com.enderio.enderio.platform.fabric.compat.jei;

import com.enderio.core.platform.fabric.transfer.FabricTransferAdapters;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import mezz.jei.api.fabric.ingredients.fluids.IJeiFluidIngredient;
import mezz.jei.api.fabric.ingredients.fluids.JeiFluidIngredient;

import java.util.List;

/**
 * JEI's fluid ingredient on Fabric ({@code FabricTypes.FLUID_STACK}: {@link IJeiFluidIngredient}, a
 * {@code FluidVariant} plus an amount in droplets) for the shared JEI integration, which works with Ender IO's
 * {@link FluidStack} in millibuckets. The calls are put into the shared {@code compat.jei} sources by the
 * {@code jeiSourcePatches} of {@code enderio-fabric/build.gradle.kts}.
 *
 * <p>Only loaded by the JEI integration, i.e. only when JEI is present.</p>
 */
public final class FabricJeiFluids {
    private FabricJeiFluids() {
    }

    /** Ender IO fluid stacks (mB) as JEI ingredients (droplets). Empty stacks are left out. */
    public static List<IJeiFluidIngredient> of(List<FluidStack> stacks) {
        return stacks.stream()
            .filter(stack -> !stack.isEmpty())
            .<IJeiFluidIngredient>map(stack -> new JeiFluidIngredient(FabricTransferAdapters.variant(stack),
                FabricTransferAdapters.toDroplets(stack.getAmount())))
            .toList();
    }

    /** A millibucket amount or tank capacity in droplets, JEI's unit on Fabric. */
    public static long droplets(long millibuckets) {
        return Math.max(0, millibuckets) * FabricTransferAdapters.DROPLETS_PER_MB;
    }

    /**
     * A JEI fluid ingredient (from a ghost drag into a fluid filter) as an Ender IO fluid stack: whole millibuckets,
     * at least 1 mB, so a filter never receives an empty stack for a real fluid.
     */
    public static FluidStack toFluidStack(Object ingredient) {
        if (ingredient instanceof IJeiFluidIngredient fluid && !fluid.getFluidVariant().isBlank()) {
            var variant = fluid.getFluidVariant();
            int millibuckets = Math.max(1, FabricTransferAdapters.toMillibuckets(fluid.getAmount()));
            return new FluidStack(variant.getFluid(), millibuckets, variant.getComponentsPatch());
        }
        return FluidStack.EMPTY;
    }
}
