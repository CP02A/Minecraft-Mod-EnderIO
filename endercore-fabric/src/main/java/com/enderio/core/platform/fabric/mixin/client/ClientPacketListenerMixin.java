package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Block entity update packets: calls {@link EnderBlockEntity#onDataPacket} instead of loading the data directly, as
 * NeoForge's {@code IBlockEntityExtension#onDataPacket} hook does (its default also just loads the data).
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @WrapOperation(method = "lambda$handleBlockEntityData$0", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/entity/BlockEntity;loadWithComponents(Lnet/minecraft/world/level/storage/ValueInput;)V"))
    private void endercore$onDataPacket(BlockEntity blockEntity, ValueInput input, Operation<Void> original) {
        if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
            enderBlockEntity.onDataPacket(((ClientPacketListener) (Object) this).getConnection(), input);
        } else {
            original.call(blockEntity, input);
        }
    }
}
