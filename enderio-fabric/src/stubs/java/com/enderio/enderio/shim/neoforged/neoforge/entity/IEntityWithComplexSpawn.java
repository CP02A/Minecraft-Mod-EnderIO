package com.enderio.enderio.shim.neoforged.neoforge.entity;

import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * enderio-fabric compile stub for NeoForge's {@code IEntityWithComplexSpawn} ({@code PaintedSandEntity}). Nothing
 * calls these methods on Fabric yet, so a falling painted block reaches clients without its paint (TODO: a spawn
 * payload or tracked data).
 */
public interface IEntityWithComplexSpawn {
    void writeSpawnData(RegistryFriendlyByteBuf buffer);

    void readSpawnData(RegistryFriendlyByteBuf additionalData);
}
