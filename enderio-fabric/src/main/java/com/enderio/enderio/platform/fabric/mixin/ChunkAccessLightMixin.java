package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Light sources of a chunk being lit: blocks with position-dependent light count as candidates whatever their state's
 * own emission is (NeoForge asks {@code getLightEmission(level, pos)} here). {@link BlockLightEngineMixin} then reads
 * the real value; candidates that emit nothing propagate nothing.
 */
@Mixin(ChunkAccess.class)
public abstract class ChunkAccessLightMixin {
    @WrapOperation(method = "lambda$findBlockLightSources$0", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I"))
    private static int enderio$positionalLightSource(BlockState state, Operation<Integer> original) {
        int emission = original.call(state);
        return emission == 0 && FabricExtensions.hasPositionalLight(state.getBlock()) ? 1 : emission;
    }
}
