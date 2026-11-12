package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Block entity data in chunk packets: calls {@link EnderBlockEntity#handleUpdateTag} (which also reads Ender IO's
 * synced data slots) instead of loading the data directly, as NeoForge's {@code IBlockEntityExtension#handleUpdateTag}
 * hook does. Client only.
 */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @WrapOperation(method = "lambda$replaceWithPacketData$0", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/entity/BlockEntity;loadWithComponents(Lnet/minecraft/world/level/storage/ValueInput;)V"))
    private void endercore$handleUpdateTag(BlockEntity blockEntity, ValueInput input, Operation<Void> original) {
        if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
            enderBlockEntity.handleUpdateTag(input);
        } else {
            original.call(blockEntity, input);
        }
    }
}
