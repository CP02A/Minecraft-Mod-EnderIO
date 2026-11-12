package com.enderio.enderio.client.content.conduits;

import com.enderio.enderio.api.conduits.Conduit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * enderio-fabric stand-in for the conduit break particles (client packages excluded until the Fabric client phase).
 * The conduit bundle only calls it on the client side; no particles on Fabric yet.
 */
public final class ConduitBreakParticle {
    private ConduitBreakParticle() {
    }

    public static void addDestroyEffects(BlockPos pos, BlockState state, Conduit<?, ?> conduit) {
    }

    public static void addCrackEffects(BlockPos pos, BlockState state, Conduit<?, ?> conduit, Direction side) {
    }

    public static void spawnParticle(BlockPos blockpos, Conduit<?, ?> conduit, double x, double y, double z,
        double xSpeed, float ySpeed, double zSpeed) {
    }
}
