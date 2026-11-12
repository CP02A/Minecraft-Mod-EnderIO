package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents.TeleportCause;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code EntityTeleportEvent.EnderPearl}: a player's landing ender pearl fires
 * {@link FabricPlatformEvents#ENTITY_TELEPORT}; a cancelled teleport does not happen (no fall damage either), a changed
 * target is used. Unlike NeoForge the endermite roll and the landing sound still happen when cancelled.
 */
@Mixin(ThrownEnderpearl.class)
public abstract class ThrownEnderpearlTeleportMixin {
    @WrapOperation(method = "onHit", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;"))
    private ServerPlayer endercore$fireTeleport(ServerPlayer player, TeleportTransition transition,
        Operation<ServerPlayer> original) {
        Vec3 target = FabricPlatformEvents.fireTeleport(player, transition.newLevel(), transition.position(),
            TeleportCause.ENDER_PEARL);
        if (target == null) {
            return null;
        }

        return original.call(player, target.equals(transition.position()) ? transition : transition.withPosition(target));
    }
}
