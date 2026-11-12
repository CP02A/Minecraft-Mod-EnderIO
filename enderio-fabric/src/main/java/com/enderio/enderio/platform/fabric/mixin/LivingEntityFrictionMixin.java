package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Position-aware friction for painted blocks and conduit facades (NeoForge: {@code IBlockExtension#getFriction} with
 * level, position and entity). Only Ender IO's own blocks are changed; every other block keeps vanilla's value.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFrictionMixin extends Entity {
    protected LivingEntityFrictionMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @WrapOperation(method = "travelInAir", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float enderio$paintedFriction(Block block, Operation<Float> original) {
        if (!FabricExtensions.hasPositionalFriction(block)) {
            return original.call(block);
        }

        BlockPos pos = this.getBlockPosBelowThatAffectsMyMovement();
        return FabricExtensions.getFriction(this.level().getBlockState(pos), this.level(), pos, this);
    }
}
