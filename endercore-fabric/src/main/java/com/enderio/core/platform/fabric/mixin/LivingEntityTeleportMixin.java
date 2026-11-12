package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents.TeleportCause;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge's {@code EntityTeleportEvent.ItemConsumption} and {@code EnderEntity} in
 * {@code LivingEntity#checkPositionAndTeleport}: once a random teleport's target is valid, a consumed item's
 * {@code teleport_randomly} effect (chorus fruit; see {@code TeleportRandomlyConsumeEffectMixin}) or an enderman fires
 * {@link FabricPlatformEvents#ENTITY_TELEPORT}. Other random teleports (cats, other mods) fire nothing, as on
 * NeoForge. A cancelled teleport fails ({@code randomTeleport} returns false), a changed target is used.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityTeleportMixin {
    @WrapOperation(method = "checkPositionAndTeleport", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void endercore$fireTeleport(LivingEntity entity, double x, double y, double z, Operation<Void> original,
        @Cancellable CallbackInfoReturnable<Boolean> cir) {
        TeleportCause cause = FabricPlatformEvents.randomTeleportCause(entity);
        if (cause == null || !(entity.level() instanceof ServerLevel level)) {
            original.call(entity, x, y, z);
            return;
        }

        Vec3 target = FabricPlatformEvents.fireTeleport(entity, level, new Vec3(x, y, z), cause);
        if (target == null) {
            cir.setReturnValue(false);
            return;
        }

        original.call(entity, target.x, target.y, target.z);
    }
}
