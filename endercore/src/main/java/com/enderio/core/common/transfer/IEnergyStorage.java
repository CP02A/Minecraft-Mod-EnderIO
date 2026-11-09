package com.enderio.core.common.transfer;

/**
 * An energy buffer with simulate/execute semantics.
 */
public interface IEnergyStorage {
    /**
     * @return the amount of energy that was (or would be) accepted.
     */
    int receiveEnergy(int toReceive, boolean simulate);

    /**
     * @return the amount of energy that was (or would be) extracted.
     */
    int extractEnergy(int toExtract, boolean simulate);

    int getEnergyStored();

    int getMaxEnergyStored();

    boolean canExtract();

    boolean canReceive();
}
