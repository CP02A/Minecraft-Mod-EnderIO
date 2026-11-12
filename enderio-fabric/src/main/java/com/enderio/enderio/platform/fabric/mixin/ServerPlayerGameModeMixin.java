package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code IBlockExtension#onDestroyedByPlayer}: a player breaking a block lets the block decide what is
 * removed. NeoForge's patched {@code ServerPlayerGameMode#destroyBlock} calls it instead of {@code Level#removeBlock};
 * here only blocks with an Ender IO override do (the conduit bundle removes one conduit or the facade and keeps the
 * block, returning false, so vanilla drops nothing more). {@code willHarvest} is computed like NeoForge, before the
 * removal.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean enderio$onDestroyedByPlayer(ServerLevel level, BlockPos pos, boolean movedByPiston,
        Operation<Boolean> original, @Local(ordinal = 1) BlockState adjustedState) {
        if (!FabricExtensions.hasDestroyedByPlayer(adjustedState.getBlock())) {
            return original.call(level, pos, movedByPiston);
        }

        boolean willHarvest = !player.preventsBlockDrops() && player.hasCorrectToolForDrops(adjustedState);
        return FabricExtensions.destroyedByPlayer(adjustedState, level, pos, player, player.getMainHandItem().copy(),
            willHarvest, level.getFluidState(pos));
    }
}
