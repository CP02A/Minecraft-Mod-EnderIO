package com.enderio.core.common.transfer;

import net.minecraft.util.Mth;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

/**
 * A basic {@link IEnergyStorage} with insert and extract rate limits.
 */
public class EnergyStorage implements IEnergyStorage, ValueIOSerializable {
    public static final String ENERGY_KEY = "energy";

    protected int energy;
    protected int capacity;
    protected int maxReceive;
    protected int maxExtract;

    public EnergyStorage(int capacity) {
        this(capacity, capacity, capacity, 0);
    }

    public EnergyStorage(int capacity, int maxTransfer) {
        this(capacity, maxTransfer, maxTransfer, 0);
    }

    public EnergyStorage(int capacity, int maxReceive, int maxExtract) {
        this(capacity, maxReceive, maxExtract, 0);
    }

    public EnergyStorage(int capacity, int maxReceive, int maxExtract, int energy) {
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
        this.energy = Mth.clamp(energy, 0, capacity);
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        if (!canReceive() || toReceive <= 0) {
            return 0;
        }

        int received = Mth.clamp(capacity - energy, 0, Math.min(maxReceive, toReceive));
        if (!simulate) {
            energy += received;
        }

        return received;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        if (!canExtract() || toExtract <= 0) {
            return 0;
        }

        int extracted = Math.min(energy, Math.min(maxExtract, toExtract));
        if (!simulate) {
            energy -= extracted;
        }

        return extracted;
    }

    @Override
    public int getEnergyStored() {
        return energy;
    }

    @Override
    public int getMaxEnergyStored() {
        return capacity;
    }

    @Override
    public boolean canExtract() {
        return maxExtract > 0;
    }

    @Override
    public boolean canReceive() {
        return maxReceive > 0;
    }

    @Override
    public void serialize(ValueOutput output) {
        output.putInt(ENERGY_KEY, energy);
    }

    @Override
    public void deserialize(ValueInput input) {
        energy = Mth.clamp(input.getIntOr(ENERGY_KEY, 0), 0, capacity);
    }
}
