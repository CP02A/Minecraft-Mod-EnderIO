package com.enderio.enderio.content.conduits.type.energy;

import com.enderio.core.common.transfer.IEnergyStorage;

/**
 * An empty energy storage that reports it can be extracted from, so neighbouring blocks still connect to the conduit.
 */
public class EnergyConduitStorageStub implements IEnergyStorage {
    public static final EnergyConduitStorageStub INSTANCE = new EnergyConduitStorageStub();

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        return 0;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return 0;
    }

    @Override
    public int getMaxEnergyStored() {
        return 0;
    }

    @Override
    public boolean canExtract() {
        return true;
    }

    @Override
    public boolean canReceive() {
        return false;
    }
}
