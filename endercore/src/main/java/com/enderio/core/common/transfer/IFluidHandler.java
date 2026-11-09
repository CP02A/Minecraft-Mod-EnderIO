package com.enderio.core.common.transfer;

import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A tanked fluid inventory with simulate/execute semantics.
 */
public interface IFluidHandler {
    enum FluidAction {
        EXECUTE,
        SIMULATE;

        public boolean execute() {
            return this == EXECUTE;
        }

        public boolean simulate() {
            return this == SIMULATE;
        }
    }

    int getTanks();

    /**
     * @return the fluid in the tank. Callers must not modify the returned stack.
     */
    FluidStack getFluidInTank(int tank);

    int getTankCapacity(int tank);

    boolean isFluidValid(int tank, FluidStack stack);

    /**
     * @return the amount of fluid that was (or would be) filled.
     */
    int fill(FluidStack resource, FluidAction action);

    /**
     * Drain a specific fluid, matching fluid and components.
     */
    FluidStack drain(FluidStack resource, FluidAction action);

    /**
     * Drain any fluid, up to {@code maxDrain}.
     */
    FluidStack drain(int maxDrain, FluidAction action);
}
