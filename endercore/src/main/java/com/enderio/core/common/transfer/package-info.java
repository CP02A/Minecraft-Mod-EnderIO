/**
 * Ender IO's own simulate/execute style transfer interfaces.
 * <p>
 * As of Minecraft 26.x, NeoForge replaced {@code IItemHandler}, {@code IFluidHandler} and {@code IEnergyStorage}
 * with its transactional {@code ResourceHandler}/{@code EnergyHandler} API. Ender IO's machines, conduits and tanks
 * are built around the simple simulate/execute model, so these interfaces preserve that model inside the mod.
 * {@link com.enderio.core.common.transfer.TransferAdapters} bridges them to and from the loader's transfer API,
 * which keeps all loader-specific transfer code in one place.
 */
@javax.annotation.ParametersAreNonnullByDefault
package com.enderio.core.common.transfer;
