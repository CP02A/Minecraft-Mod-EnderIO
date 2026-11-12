package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Position-aware friction of painted blocks for item entities (see {@link LivingEntityFrictionMixin}).
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityFrictionMixin extends Entity {
    protected ItemEntityFrictionMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float enderio$paintedFriction(Block block, Operation<Float> original) {
        if (!FabricExtensions.hasPositionalFriction(block)) {
            return original.call(block);
        }

        BlockPos pos = this.getBlockPosBelowThatAffectsMyMovement();
        return FabricExtensions.getFriction(this.level().getBlockState(pos), this.level(), pos, this);
    }
}
