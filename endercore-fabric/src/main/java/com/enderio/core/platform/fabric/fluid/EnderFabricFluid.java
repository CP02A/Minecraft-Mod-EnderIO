package com.enderio.core.platform.fabric.fluid;

import com.enderio.core.common.fluid.FluidBehaviour;
import com.enderio.core.common.fluid.FluidDefinition;
import com.enderio.core.common.fluid.FluidProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The Fabric fluid for {@code FluidDeferredRegister}: the same behaviour as NeoForge's {@code BaseFlowingFluid} (which
 * copies vanilla water), driven by Ender IO's {@link FluidProperties} and {@link FluidBehaviour}.
 */
public abstract class EnderFabricFluid extends FlowingFluid {
    private final FluidDefinition definition;
    private final FluidProperties properties;
    private final @Nullable FluidBehaviour behaviour;

    protected EnderFabricFluid(FluidDefinition definition) {
        this.definition = definition;
        this.properties = definition.properties();
        this.behaviour = definition.behaviour();
    }

    public FluidDefinition definition() {
        return definition;
    }

    @Override
    public Fluid getFlowing() {
        return definition.holders().flowing().get();
    }

    @Override
    public Fluid getSource() {
        return definition.holders().source().get();
    }

    @Override
    protected boolean canConvertToSource(ServerLevel level) {
        return properties.canConvertToSource();
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        Block.dropResources(state, level, pos, blockEntity);
    }

    @Override
    protected int getSlopeFindDistance(LevelReader level) {
        return properties.slopeFindDistance();
    }

    @Override
    protected int getDropOff(LevelReader level) {
        return properties.levelDecreasePerBlock();
    }

    @Override
    public Item getBucket() {
        var bucket = definition.holders().bucket();
        return bucket != null ? bucket.get() : Items.AIR;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid other,
        Direction direction) {
        return direction == Direction.DOWN && !isSame(other);
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return properties.tickRate();
    }

    @Override
    protected float getExplosionResistance() {
        return properties.explosionResistance();
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        LiquidBlock block = definition.holders().block().get();
        return block != null ? block.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state))
            : Blocks.AIR.defaultBlockState();
    }

    @Override
    public boolean isSame(Fluid other) {
        return other == getSource() || other == getFlowing();
    }

    @Override
    public Optional<SoundEvent> getPickupSound() {
        return Optional.ofNullable(properties.fillSound());
    }

    @Override
    protected boolean isRandomlyTicking() {
        return behaviour != null && behaviour.isRandomlyTicking();
    }

    @Override
    protected void randomTick(ServerLevel level, BlockPos pos, FluidState state, RandomSource random) {
        if (behaviour != null) {
            behaviour.randomTick(level, pos, state, random);
        }
    }

    @Override
    protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
        if (behaviour != null) {
            behaviour.animateTick(level, pos, state, random);
        }
    }

    public static class Flowing extends EnderFabricFluid {
        public Flowing(FluidDefinition definition) {
            super(definition);
            registerDefaultState(getStateDefinition().any().setValue(LEVEL, 7));
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }
    }

    public static class Source extends EnderFabricFluid {
        public Source(FluidDefinition definition) {
            super(definition);
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }
    }
}
