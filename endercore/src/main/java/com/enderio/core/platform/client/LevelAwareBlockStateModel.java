package com.enderio.core.platform.client;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * A block state model whose parts depend on the level (e.g. on {@link PlatformClient#getModelData}), loader-neutral.
 * <p>
 * The level-aware methods have exactly the signatures of NeoForge's {@code BlockStateModelExtension}, so on NeoForge
 * they override those directly (this interface replaces {@code DynamicBlockStateModel}; its methods are declared
 * without {@code @Override} so the interface compiles where {@link BlockStateModel} has no such methods). Fabric
 * calls them from Ender IO's adapter to {@code FabricBlockStateModel#emitQuads}.
 */
public interface LevelAwareBlockStateModel extends BlockStateModel {

    /**
     * Without a level: the parts for an empty level (as NeoForge's {@code DynamicBlockStateModel}).
     */
    @Override
    @Deprecated
    default void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, Blocks.AIR.defaultBlockState(), random, parts);
    }

    void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
        List<BlockStateModelPart> parts);

    default Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return particleMaterial();
    }

    default int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return materialFlags();
    }
}
