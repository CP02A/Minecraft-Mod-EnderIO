package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code IBlockExtension#addLandingEffects} (server side: {@code LivingEntity#checkFallDamage} sends the
 * landing particles to the clients): the block's override runs first and, if it returns true, vanilla's block
 * particles are not sent. Only blocks with an Ender IO override (conduit bundles: the facade's particles) change.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityLandingEffectsMixin {
    @WrapOperation(method = "checkFallDamage", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private int enderio$landingEffects(ServerLevel level, ParticleOptions particle, double x, double y, double z,
        int count, double xDist, double yDist, double zDist, double speed, Operation<Integer> original,
        @Local(argsOnly = true) BlockState onState, @Local(argsOnly = true) BlockPos pos) {
        if (FabricExtensions.landingEffects(onState, level, pos, onState, (LivingEntity) (Object) this, count)) {
            return 0;
        }

        return original.call(level, particle, x, y, z, count, xDist, yDist, zDist, speed);
    }
}
