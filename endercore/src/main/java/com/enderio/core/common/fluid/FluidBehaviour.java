package com.enderio.core.common.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

/**
 * Extra behaviour for a fluid registered with
 * {@link com.enderio.core.common.registries.FluidDeferredRegister FluidDeferredRegister}, without subclassing a
 * loader's fluid class. Each platform's source and flowing fluids call these hooks (same names as vanilla's
 * {@code Fluid} methods). Replaced NeoForge-only {@code BaseFlowingFluid} subclasses (the removed
 * {@code Builder#customFluid}).
 */
public interface FluidBehaviour {

    /**
     * Whether {@link #randomTick} is called. Vanilla: {@code Fluid#isRandomlyTicking}.
     */
    default boolean isRandomlyTicking() {
        return false;
    }

    default void randomTick(ServerLevel level, BlockPos pos, FluidState state, RandomSource random) {
    }

    /**
     * Client-side display ticks (particles, sounds). Vanilla: {@code Fluid#animateTick}.
     */
    default void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
    }
}
