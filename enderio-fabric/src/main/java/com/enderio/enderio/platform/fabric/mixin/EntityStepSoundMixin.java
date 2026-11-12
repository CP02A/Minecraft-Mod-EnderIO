package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Step sounds of painted blocks and conduit facades (NeoForge: {@code IBlockStateExtension#getSoundType} with level,
 * position and entity).
 */
@Mixin(Entity.class)
public abstract class EntityStepSoundMixin {
    @WrapOperation(method = "playStepSound", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getSoundType()Lnet/minecraft/world/level/block/SoundType;"))
    private SoundType enderio$paintedStepSound(BlockState state, Operation<SoundType> original,
        @Local(argsOnly = true) BlockPos pos) {
        if (!FabricExtensions.hasPositionalSound(state.getBlock())) {
            return original.call(state);
        }

        Entity self = (Entity) (Object) this;
        return FabricExtensions.getSoundType(state, self.level(), pos, self);
    }
}
