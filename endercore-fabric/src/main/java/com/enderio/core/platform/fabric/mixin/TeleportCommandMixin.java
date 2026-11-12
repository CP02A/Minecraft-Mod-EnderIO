package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents.TeleportCause;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.LookAt;
import net.minecraft.server.commands.TeleportCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Set;

/**
 * NeoForge's {@code EntityTeleportEvent.TeleportCommand}: {@code /tp} and {@code /teleport} fire
 * {@link FabricPlatformEvents#ENTITY_TELEPORT} with {@link TeleportCause#COMMAND} before the teleport (absolute
 * target). Cancelled: nothing happens; changed target: used.
 */
@Mixin(TeleportCommand.class)
public abstract class TeleportCommandMixin {
    @WrapMethod(method = "performTeleport")
    private static void endercore$fireTeleport(CommandSourceStack source, Entity victim, ServerLevel level, double x,
        double y, double z, Set<Relative> relatives, float yRot, float xRot, @Nullable LookAt lookAt,
        Operation<Void> original) throws CommandSyntaxException {
        Vec3 target = FabricPlatformEvents.fireTeleport(victim, level, new Vec3(x, y, z), TeleportCause.COMMAND);
        if (target != null) {
            original.call(source, victim, level, target.x, target.y, target.z, relatives, yRot, xRot, lookAt);
        }
    }
}
