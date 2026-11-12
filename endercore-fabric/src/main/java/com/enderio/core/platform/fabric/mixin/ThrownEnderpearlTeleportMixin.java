package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents.TeleportCause;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code EntityTeleportEvent.EnderPearl}: a player's landing ender pearl fires
 * {@link FabricPlatformEvents#ENTITY_TELEPORT} where NeoForge fires it, right after the
 * {@code connection.isAcceptingMessages()} check and before the endermite roll. A cancelled teleport skips the whole
 * landing, as NeoForge's patch does: no endermite roll, no portal cooldown, no teleport, no fall damage and no landing
 * sound (the pearl is still discarded). A changed target is used for the teleport.
 * <p>
 * The target reported is vanilla's teleport position (the pearl's previous position); NeoForge reports and uses the
 * pearl's current position. Non-player owners fire nothing, as on NeoForge.
 */
@Mixin(ThrownEnderpearl.class)
public abstract class ThrownEnderpearlTeleportMixin {
    @WrapOperation(method = "onHit", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;isAcceptingMessages()Z"))
    private boolean endercore$fireTeleport(ServerGamePacketListenerImpl connection, Operation<Boolean> original,
        @Local ServerLevel level, @Local ServerPlayer player, @Share("target") LocalRef<Vec3> sharedTarget) {
        if (!original.call(connection)) {
            return false;
        }

        Vec3 target = FabricPlatformEvents.fireTeleport(player, level,
            ((ThrownEnderpearl) (Object) this).oldPosition(), TeleportCause.ENDER_PEARL);
        sharedTarget.set(target);
        return target != null;
    }

    @WrapOperation(method = "onHit", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;"))
    private ServerPlayer endercore$useTarget(ServerPlayer player, TeleportTransition transition,
        Operation<ServerPlayer> original, @Share("target") LocalRef<Vec3> sharedTarget) {
        Vec3 target = sharedTarget.get();
        boolean changed = target != null && !target.equals(transition.position());
        return original.call(player, changed ? transition.withPosition(target) : transition);
    }
}
