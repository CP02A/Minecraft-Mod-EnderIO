package com.enderio.enderio.platform.fabric.client.mixin;

import com.enderio.enderio.client.content.conduits.ConduitBundleClientEffects;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Conduit bundle hit and destroy particles (NeoForge: {@code IClientBlockExtensions#addHitEffects} and
 * {@code addDestroyEffects}, which NeoForge calls at these two points). Only conduit bundles are affected. Client
 * only.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void enderio$conduitDestroyEffects(BlockPos pos, BlockState state, CallbackInfo ci) {
        if (state.getBlock() instanceof ConduitBundleBlock
            && ConduitBundleClientEffects.addDestroyEffects(state, (ClientLevel) (Object) this, pos)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "addBreakingBlockEffects", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;addBreakingParticles(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void enderio$conduitHitEffects(ClientLevel level, BlockPos pos, Direction direction, BlockState state,
        Operation<Void> original) {
        if (state.getBlock() instanceof ConduitBundleBlock
            && ConduitBundleClientEffects.addHitEffects(state, level, pos, direction)) {
            return;
        }
        original.call(level, pos, direction, state);
    }
}
