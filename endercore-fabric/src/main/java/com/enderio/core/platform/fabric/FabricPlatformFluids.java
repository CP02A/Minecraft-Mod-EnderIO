package com.enderio.core.platform.fabric;

import com.enderio.core.common.fluid.FluidDefinition;
import com.enderio.core.common.fluid.FluidProperties;
import com.enderio.core.platform.PlatformFluids;
import com.enderio.core.platform.fabric.fluid.EnderFabricFluid;
import com.enderio.core.shim.neoforged.neoforge.registries.DeferredRegister;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributeHandler;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Fabric fluids: {@link EnderFabricFluid} source/flowing fluids (the same behaviour as NeoForge's
 * {@code BaseFlowingFluid}) and a {@link FluidVariantAttributeHandler} per fluid, so the Transfer API and other mods see
 * the name, light level, temperature, viscosity, gas flag and bucket sounds.
 */
public final class FabricPlatformFluids implements PlatformFluids {
    /** NeoForge viscosity units per Fabric unit: water is 1000 on NeoForge and {@link FluidConstants#WATER_VISCOSITY} (5) on Fabric. */
    static final int VISCOSITY_DIVISOR = 1000 / FluidConstants.WATER_VISCOSITY;

    @Override
    public PlatformFluids.Registrar createRegistrar(String namespace) {
        return new Registrar();
    }

    /**
     * The Transfer API attributes of a fluid with {@code properties} and the name key {@code descriptionId}.
     */
    public static FluidVariantAttributeHandler attributes(FluidProperties properties, String descriptionId) {
        return new FluidVariantAttributeHandler() {
            @Override
            public Component getName(FluidVariant variant) {
                return Component.translatable(descriptionId);
            }

            @Override
            public Optional<SoundEvent> getFillSound(FluidVariant variant) {
                return Optional.ofNullable(properties.fillSound());
            }

            @Override
            public Optional<SoundEvent> getEmptySound(FluidVariant variant) {
                return Optional.ofNullable(properties.emptySound());
            }

            @Override
            public int getLightEmission(FluidVariant variant) {
                return properties.lightLevel();
            }

            @Override
            public int getTemperature(FluidVariant variant) {
                return properties.temperature();
            }

            @Override
            public int getViscosity(FluidVariant variant, @Nullable Level level) {
                return Math.max(1, properties.viscosity() / VISCOSITY_DIVISOR);
            }

            @Override
            public boolean isLighterThanAir(FluidVariant variant) {
                return properties.isLighterThanAir();
            }
        };
    }

    private static final class Registrar implements PlatformFluids.Registrar {
        @Override
        public void add(FluidDefinition fluid) {
            var holders = fluid.holders();
            FluidVariantAttributeHandler handler = attributes(fluid.properties(), fluid.descriptionId());
            FabricRegistration.whenRegistered(List.of(holders.source(), holders.flowing()),
                () -> {
                    FluidVariantAttributes.register(holders.source().get(), handler);
                    FluidVariantAttributes.register(holders.flowing().get(), handler);
                });
        }

        @Override
        public FlowingFluid createSource(FluidDefinition fluid) {
            return new EnderFabricFluid.Source(fluid);
        }

        @Override
        public FlowingFluid createFlowing(FluidDefinition fluid) {
            return new EnderFabricFluid.Flowing(fluid);
        }

        @Override
        public List<DeferredRegister<?>> registers() {
            return List.of();
        }

        @Override
        public Object nativeFluidProperties(FluidDefinition fluid) {
            throw new UnsupportedOperationException("Builder#customFluid (NeoForge BaseFlowingFluid) is not supported"
                + " on Fabric; use Builder#behaviour for " + fluid.id());
        }

        @Override
        public @Nullable Object nativeFluidType(FluidDefinition fluid) {
            return null;
        }
    }
}
