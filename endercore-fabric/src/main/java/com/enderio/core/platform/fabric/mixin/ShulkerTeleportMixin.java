package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents.TeleportCause;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code EntityTeleportEvent.EnderEntity} for shulkers: once an attempt in {@code Shulker#teleportSomewhere}
 * has found a surface to attach to, it fires {@link FabricPlatformEvents#ENTITY_TELEPORT} with
 * {@link TeleportCause#ENDER_ENTITY} (target: the block position's corner, as NeoForge). Cancelled: this attempt fails
 * and the next one is tried, as on NeoForge. Changed target: the shulker moves to the block containing it; the
 * attachment face is still the one found for the original position, also as on NeoForge.
 */
@Mixin(Shulker.class)
public abstract class ShulkerTeleportMixin {
    @WrapOperation(method = "teleportSomewhere", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/monster/Shulker;findAttachableSurface(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Direction;"))
    private @Nullable Direction endercore$fireTeleport(Shulker shulker, BlockPos pos, Operation<Direction> original,
        @Local(ordinal = 1) LocalRef<BlockPos> target) {
        Direction attachment = original.call(shulker, pos);
        if (attachment == null || !(shulker.level() instanceof ServerLevel level)) {
            return attachment;
        }

        Vec3 from = new Vec3(pos.getX(), pos.getY(), pos.getZ());
        Vec3 to = FabricPlatformEvents.fireTeleport(shulker, level, from, TeleportCause.ENDER_ENTITY);
        if (to == null) {
            return null;
        }

        if (!to.equals(from)) {
            target.set(BlockPos.containing(to));
        }

        return attachment;
    }
}
