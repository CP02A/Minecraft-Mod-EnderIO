package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Position-dependent block light (NeoForge: {@code IBlockExtension#getLightEmission(state, level, pos)}, which the
 * patched light engine asks): conduit facades, fluid tanks, legacy machines and emitting fused quartz. Only blocks
 * with an Ender IO override change ({@link FabricExtensions#hasPositionalLight}); every other block keeps vanilla's
 * value. {@code ChunkAccessLightMixin} makes sure such blocks are found as light sources when a chunk is lit.
 */
@Mixin(BlockLightEngine.class)
public abstract class BlockLightEngineMixin {

    @WrapOperation(method = "getEmission", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I"))
    private int enderio$positionalEmission(BlockState state, Operation<Integer> original,
        @Local(argsOnly = true) long blockNode) {
        if (!FabricExtensions.hasPositionalLight(state.getBlock())) {
            return original.call(state);
        }

        return enderio$emission(state, BlockPos.of(blockNode), original);
    }

    @WrapOperation(method = "lambda$propagateLightSources$0", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I"))
    private int enderio$positionalSourceEmission(BlockState state, Operation<Integer> original,
        @Local(argsOnly = true) BlockPos pos) {
        if (!FabricExtensions.hasPositionalLight(state.getBlock())) {
            return original.call(state);
        }

        return enderio$emission(state, pos, original);
    }

    /**
     * Asks the chunk, not the level: the light engine runs on its own thread, where {@code Level#getBlockEntity}
     * returns null; the chunk's block entities can be read from there.
     */
    @Unique
    private int enderio$emission(BlockState state, BlockPos pos, Operation<Integer> original) {
        BlockGetter chunk = ((LightEngineAccessor) this).enderio$chunkSource()
            .getChunkForLighting(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        return chunk != null ? FabricExtensions.lightEmission(state, chunk, pos) : original.call(state);
    }
}
