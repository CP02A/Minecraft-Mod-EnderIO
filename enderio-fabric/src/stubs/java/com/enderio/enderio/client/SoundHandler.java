package com.enderio.enderio.client;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * enderio-fabric stand-in for the client machine sound loop (the client packages are excluded until the Fabric client
 * phase). Machines only call it on the client side; no machine sounds on Fabric yet.
 */
public final class SoundHandler {
    private SoundHandler() {
    }

    public static void playSound(BlockPos pos, SoundEvent soundEvent, SoundSource source, float volume, float pitch,
        RandomSource random, double x, double y, double z) {
    }

    public static void playSound(BlockPos pos, SoundEvent soundEvent, SoundSource source, double volume, float pitch,
        RandomSource random, double x, double y, double z) {
    }

    public static void stopSound(BlockPos pos) {
    }
}
