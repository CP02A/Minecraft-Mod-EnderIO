package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents.TeleportCause;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.commands.SpreadPlayersCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

/**
 * NeoForge's {@code EntityTeleportEvent.SpreadPlayersCommand}: each entity {@code /spreadplayers} moves fires
 * {@link FabricPlatformEvents#ENTITY_TELEPORT} with {@link TeleportCause#SPREAD_PLAYERS_COMMAND} before its teleport.
 * Cancelled: that entity stays where it is and the command goes on with the others, as on NeoForge; changed target:
 * used.
 */
@Mixin(SpreadPlayersCommand.class)
public abstract class SpreadPlayersCommandMixin {
    @WrapOperation(method = "setPlayerPositions", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FFZ)Z"))
    private static boolean endercore$fireTeleport(Entity entity, ServerLevel level, double x, double y, double z,
        Set<Relative> relatives, float yRot, float xRot, boolean resetCamera, Operation<Boolean> original) {
        Vec3 target = FabricPlatformEvents.fireTeleport(entity, level, new Vec3(x, y, z),
            TeleportCause.SPREAD_PLAYERS_COMMAND);
        if (target == null) {
            return false;
        }

        return original.call(entity, level, target.x, target.y, target.z, relatives, yRot, xRot, resetCamera);
    }
}
