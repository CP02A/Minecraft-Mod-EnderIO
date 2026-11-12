package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.content.fire_crafting.FireCraftingManager;
import com.enderio.enderio.content.machines.powered_spawner.MobSpawnTask;
import com.enderio.enderio.platform.fabric.SpawnCancellable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.redstone.Orientation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Server level hooks NeoForge fires as events:
 * <ul>
 *     <li>{@code BlockEvent.NeighborNotifyEvent} (fire crafting)</li>
 *     <li>{@code EntityTickEvent.Pre} (spawner mobs without AI)</li>
 *     <li>the cancellation of {@code FinalizeSpawnEvent} (see {@link MobMixin})</li>
 * </ul>
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V",
        at = @At("HEAD"))
    private void enderio$onNeighborNotify(BlockPos pos, Block block, @Nullable Orientation orientation, CallbackInfo ci) {
        FireCraftingManager.onNeighborNotify((ServerLevel) (Object) this, pos);
    }

    @Inject(method = "tickNonPassenger", at = @At("HEAD"))
    private void enderio$onEntityTickPre(Entity entity, CallbackInfo ci) {
        MobSpawnTask.tickNoAIMobs(entity);
    }

    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void enderio$refuseCancelledSpawn(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof SpawnCancellable cancellable && cancellable.enderio$isSpawnCancelled()) {
            cir.setReturnValue(false);
        }
    }
}
