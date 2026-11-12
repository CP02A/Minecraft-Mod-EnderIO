package com.enderio.core.platform.neoforge;

import com.enderio.core.common.fluid.FluidBehaviour;
import com.enderio.core.common.fluid.FluidDefinition;
import com.enderio.core.common.fluid.FluidProperties;
import com.enderio.core.platform.PlatformFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One {@link FluidType} per fluid in a {@code DeferredRegister} per namespace, and {@link BaseFlowingFluid} source and
 * flowing fluids (subclassed only when the fluid has a {@link FluidBehaviour}).
 */
public final class NeoForgePlatformFluids implements PlatformFluids {
    @Override
    public PlatformFluids.Registrar createRegistrar(String namespace) {
        return new Registrar(namespace);
    }

    /**
     * Maps Ender IO's properties to NeoForge's fluid type properties.
     */
    public static FluidType.Properties fluidTypeProperties(FluidProperties properties) {
        FluidType.Properties result = FluidType.Properties.create()
            .lightLevel(properties.lightLevel())
            .density(properties.density())
            .temperature(properties.temperature())
            .viscosity(properties.viscosity())
            .rarity(properties.rarity())
            .motionScale(properties.motionScale())
            .canPushEntity(properties.canPushEntity())
            .canSwim(properties.canSwim())
            .canDrown(properties.canDrown())
            .fallDistanceModifier(properties.fallDistanceModifier())
            .canExtinguish(properties.canExtinguish())
            .canConvertToSource(properties.canConvertToSource())
            .supportsBoating(properties.supportsBoating())
            .canHydrate(properties.canHydrate());
        if (properties.descriptionId() != null) {
            result.descriptionId(properties.descriptionId());
        }

        if (properties.fillSound() != null) {
            result.sound(SoundActions.BUCKET_FILL, properties.fillSound());
        }

        if (properties.emptySound() != null) {
            result.sound(SoundActions.BUCKET_EMPTY, properties.emptySound());
        }

        return result;
    }

    private static final class Registrar implements PlatformFluids.Registrar {
        private final DeferredRegister<FluidType> fluidTypes;
        private final Map<FluidDefinition, DeferredHolder<FluidType, FluidType>> types = new HashMap<>();

        private Registrar(String namespace) {
            fluidTypes = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, namespace);
        }

        @Override
        public void add(FluidDefinition fluid) {
            FluidType.Properties properties = fluidTypeProperties(fluid.properties());
            types.put(fluid, fluidTypes.register(fluid.id().getPath(), () -> new FluidType(properties)));
        }

        @Override
        public FlowingFluid createSource(FluidDefinition fluid) {
            var behaviour = fluid.behaviour();
            return behaviour == null ? new BaseFlowingFluid.Source(properties(fluid))
                : new BehaviourSource(properties(fluid), behaviour);
        }

        @Override
        public FlowingFluid createFlowing(FluidDefinition fluid) {
            var behaviour = fluid.behaviour();
            return behaviour == null ? new BaseFlowingFluid.Flowing(properties(fluid))
                : new BehaviourFlowing(properties(fluid), behaviour);
        }

        @Override
        public List<DeferredRegister<?>> registers() {
            return List.of(fluidTypes);
        }

        @Override
        public Object nativeFluidProperties(FluidDefinition fluid) {
            return properties(fluid);
        }

        @Override
        public @Nullable Object nativeFluidType(FluidDefinition fluid) {
            return type(fluid);
        }

        private DeferredHolder<FluidType, FluidType> type(FluidDefinition fluid) {
            return Objects.requireNonNull(types.get(fluid), () -> "Fluid " + fluid.id() + " was not added");
        }

        private BaseFlowingFluid.Properties properties(FluidDefinition fluid) {
            var holders = fluid.holders();
            var properties = fluid.properties();
            //noinspection DataFlowIssue - allow bucket supplier to be null.
            return new BaseFlowingFluid.Properties(type(fluid), holders.source(), holders.flowing())
                .block(holders.block())
                .bucket(holders.bucket())
                .slopeFindDistance(properties.slopeFindDistance())
                .levelDecreasePerBlock(properties.levelDecreasePerBlock())
                .explosionResistance(properties.explosionResistance())
                .tickRate(properties.tickRate());
        }
    }

    private static final class BehaviourSource extends BaseFlowingFluid.Source {
        private final FluidBehaviour behaviour;

        private BehaviourSource(Properties properties, FluidBehaviour behaviour) {
            super(properties);
            this.behaviour = behaviour;
        }

        @Override
        protected boolean isRandomlyTicking() {
            return behaviour.isRandomlyTicking();
        }

        @Override
        protected void randomTick(ServerLevel level, BlockPos pos, FluidState state, RandomSource random) {
            behaviour.randomTick(level, pos, state, random);
        }

        @Override
        protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            behaviour.animateTick(level, pos, state, random);
        }
    }

    private static final class BehaviourFlowing extends BaseFlowingFluid.Flowing {
        private final FluidBehaviour behaviour;

        private BehaviourFlowing(Properties properties, FluidBehaviour behaviour) {
            super(properties);
            this.behaviour = behaviour;
        }

        @Override
        protected boolean isRandomlyTicking() {
            return behaviour.isRandomlyTicking();
        }

        @Override
        protected void randomTick(ServerLevel level, BlockPos pos, FluidState state, RandomSource random) {
            behaviour.randomTick(level, pos, state, random);
        }

        @Override
        protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            behaviour.animateTick(level, pos, state, random);
        }
    }
}
