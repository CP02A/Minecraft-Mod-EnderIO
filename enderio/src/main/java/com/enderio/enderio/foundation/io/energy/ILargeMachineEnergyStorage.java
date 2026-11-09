package com.enderio.enderio.foundation.io.energy;

import com.enderio.core.common.transfer.IEnergyStorage;

/**
 * Machine energy storage extensions.
 */
// NOTE: Using 'I' prefix here for consistency with Neo EnergyStorage
public interface ILargeMachineEnergyStorage extends IEnergyStorage {

    long getLargeEnergyStored();

    long getLargeMaxEnergyStored();
}
