package com.enderio.core.platform;

import com.enderio.core.common.fluid.FluidDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Creates the fluids of a {@link com.enderio.core.common.registries.FluidDeferredRegister FluidDeferredRegister}.
 * <p>
 * NeoForge: a {@code FluidType} per fluid (in its own {@code DeferredRegister}) and {@code BaseFlowingFluid}
 * source/flowing fluids. Fabric: Ender IO's own {@code FlowingFluid} subclasses plus {@code FluidVariantAttributes}
 * (name, light, temperature, viscosity, sounds) for the Transfer API.
 */
public interface PlatformFluids {

    /**
     * Creates the platform part of one {@code FluidDeferredRegister}. Call during mod construction.
     */
    Registrar createRegistrar(String namespace);

    interface Registrar {

        /**
         * Called once per fluid when its builder registers, after its holders are created and before any of its
         * objects exist.
         */
        void add(FluidDefinition fluid);

        /**
         * Creates the source fluid. Called from the fluid's registry supplier.
         */
        FlowingFluid createSource(FluidDefinition fluid);

        /**
         * Creates the flowing fluid. Called from the fluid's registry supplier.
         */
        FlowingFluid createFlowing(FluidDefinition fluid);

        /**
         * The platform's own registers for these fluids, registered before the fluids (NeoForge: the fluid types;
         * Fabric: none).
         */
        List<DeferredRegister<?>> registers();

        /**
         * NeoForge only, for the deprecated {@code Builder#customFluid} bridge: a new
         * {@code BaseFlowingFluid.Properties} for {@code fluid}.
         *
         * @throws UnsupportedOperationException on other loaders
         */
        @Deprecated
        Object nativeFluidProperties(FluidDefinition fluid);

        /**
         * NeoForge only, for the deprecated {@code FluidDeferredHolders#type()}: the fluid type holder, or null on
         * loaders without fluid types.
         */
        @Deprecated
        @Nullable
        Object nativeFluidType(FluidDefinition fluid);
    }
}
