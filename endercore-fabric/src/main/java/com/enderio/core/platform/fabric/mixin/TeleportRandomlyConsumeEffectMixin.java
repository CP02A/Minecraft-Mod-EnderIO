package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge passes the consumed stack to {@code randomTeleport} here, so that the teleport fires
 * {@code EntityTeleportEvent.ItemConsumption}. On Fabric the call runs inside
 * {@link FabricPlatformEvents#runItemConsumptionTeleport}; {@code LivingEntityTeleportMixin} then reports
 * {@link FabricPlatformEvents.TeleportCause#ITEM_CONSUMPTION}.
 */
@Mixin(TeleportRandomlyConsumeEffect.class)
public abstract class TeleportRandomlyConsumeEffectMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;randomTeleport(DDDZLnet/minecraft/tags/TagKey;)Z"))
    private boolean endercore$markItemConsumption(LivingEntity user, double x, double y, double z,
        boolean showParticles, TagKey<Block> avoidanceTag, Operation<Boolean> original) {
        return FabricPlatformEvents.runItemConsumptionTeleport(
            () -> original.call(user, x, y, z, showParticles, avoidanceTag));
    }
}
