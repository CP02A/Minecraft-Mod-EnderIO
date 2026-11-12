package com.enderio.enderio.content.misc_blocks;

import com.enderio.core.common.fluid.FluidBehaviour;
import com.enderio.core.platform.Services;
import com.enderio.enderio.init.EIOAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * Fire water: random ticks perform fire crafting and spread fire like lava. Used for both the source and the flowing
 * fluid (the platform's fluid classes call it).
 */
public final class FireWaterBehaviour implements FluidBehaviour {
    public static final FireWaterBehaviour INSTANCE = new FireWaterBehaviour();

    private FireWaterBehaviour() {
    }

    @Override
    public boolean isRandomlyTicking() {
        return true;
    }

    @Override
    public void randomTick(ServerLevel level, BlockPos pos, FluidState state, RandomSource random) {
        performFireCrafting(level, pos);
        spreadFire(level, pos, random);
    }

    private void performFireCrafting(ServerLevel level, BlockPos pos) {
        var fireCraftingManager = EIOAttachments.FIRE_CRAFTING_MANAGER.get(level);
        fireCraftingManager.tryPerformFireCrafting(level, pos);
    }

    // Fire logic copied from LavaFluid.
    private void spreadFire(ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.canSpreadFireAround(pos)) {
            return;
        }

        int i = random.nextInt(3);
        if (i > 0) {
            BlockPos blockpos = pos;

            for (int j = 0; j < i; ++j) {
                blockpos = blockpos.offset(random.nextInt(3) - 1, 1, random.nextInt(3) - 1);
                if (!level.isLoaded(blockpos)) {
                    return;
                }

                BlockState blockstate = level.getBlockState(blockpos);
                if (blockstate.isAir()) {
                    if (this.hasFlammableNeighbours(level, blockpos)) {
                        level.setBlockAndUpdate(blockpos, Services.GAMEPLAY.onFluidPlaceBlock(level, blockpos, pos,
                            BaseFireBlock.getState(level, blockpos)));
                        return;
                    }
                } else if (blockstate.is(BlockTags.BLOCKS_LAVA_FIRE_SPREAD)) {
                    return;
                }
            }
        } else {
            for (int k = 0; k < 3; ++k) {
                BlockPos blockpos1 = pos.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
                if (!level.isLoaded(blockpos1)) {
                    return;
                }

                if (level.isEmptyBlock(blockpos1.above()) && this.isFlammable(level, blockpos1, Direction.UP)) {
                    level.setBlockAndUpdate(blockpos1.above(), Services.GAMEPLAY.onFluidPlaceBlock(level,
                        blockpos1.above(), pos, BaseFireBlock.getState(level, blockpos1)));
                }
            }
        }
    }

    private boolean hasFlammableNeighbours(LevelReader level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (this.isFlammable(level, pos.relative(direction), direction.getOpposite())) {
                return true;
            }
        }

        return false;
    }

    private boolean isFlammable(LevelReader level, BlockPos pos, Direction face) {
        if (pos.getY() >= level.getMinY() && pos.getY() <= level.getMaxY() && !level.hasChunkAt(pos)) {
            return false;
        } else {
            BlockState state = level.getBlockState(pos);
            return Services.GAMEPLAY.isIgnitedByLava(state, level, pos, face);
        }
    }
}
