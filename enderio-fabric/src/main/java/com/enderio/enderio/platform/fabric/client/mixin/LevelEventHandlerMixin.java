package com.enderio.enderio.platform.fabric.client.mixin;

import com.enderio.enderio.client.content.conduits.ConduitBundleClientEffects;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Conduit bundle break sound (NeoForge: {@code IClientBlockExtensions#playBreakSound}, which replaces the sound of
 * level event 2001, block destroyed). Only conduit bundles are affected; the destroy particles still run. Client
 * only.
 */
@Mixin(LevelEventHandler.class)
public abstract class LevelEventHandlerMixin {
    @Unique
    private static final int enderio$BLOCK_DESTROYED = 2001;

    @WrapOperation(method = "levelEvent", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
    private void enderio$conduitBreakSound(ClientLevel level, BlockPos soundPos, SoundEvent sound, SoundSource source,
        float volume, float pitch, boolean distanceDelay, Operation<Void> original,
        @Local(argsOnly = true, ordinal = 0) int type, @Local(argsOnly = true) BlockPos pos,
        @Local(argsOnly = true, ordinal = 1) int data) {
        if (type == enderio$BLOCK_DESTROYED) {
            BlockState state = Block.stateById(data);
            if (state.getBlock() instanceof ConduitBundleBlock
                && ConduitBundleClientEffects.playBreakSound(state, level, pos)) {
                return;
            }
        }
        original.call(level, soundPos, sound, source, volume, pitch, distanceDelay);
    }
}
