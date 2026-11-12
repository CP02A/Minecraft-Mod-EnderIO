package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.content.paint.item.PaintedBlockItem;
import com.enderio.enderio.platform.fabric.FabricExtensions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Block placement hooks of painted blocks:
 * <ul>
 *     <li>NeoForge's {@code IItemExtension#onBlockPlacedBy} (called right after {@code Block#setPlacedBy}): painted
 *     block items apply their paint there;</li>
 *     <li>the place sound (NeoForge: {@code BlockItem#getPlaceSound(state, level, pos, player)} and the
 *     position-aware {@code getSoundType} for volume and pitch).</li>
 * </ul>
 */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    @WrapOperation(method = "place", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/Block;setPlacedBy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private void enderio$onBlockPlacedBy(Block block, Level level, BlockPos pos, BlockState state,
        @Nullable LivingEntity placer, ItemStack stack, Operation<Void> original,
        @Local(argsOnly = true) BlockPlaceContext context) {
        original.call(block, level, pos, state, placer, stack);
        if ((Object) this instanceof PaintedBlockItem paintedItem) {
            paintedItem.onBlockPlacedBy(context, level, pos, state, placer instanceof Player player ? player : null, stack);
        }
    }

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getSoundType()Lnet/minecraft/world/level/block/SoundType;"))
    private SoundType enderio$paintedPlaceSound(BlockState state, Operation<SoundType> original,
        @Local(argsOnly = true) BlockPlaceContext context) {
        if (!FabricExtensions.hasPositionalSound(state.getBlock())) {
            return original.call(state);
        }

        return FabricExtensions.soundType(state, context.getLevel(), context.getClickedPos(), context.getPlayer());
    }

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/BlockItem;getPlaceSound(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/sounds/SoundEvent;"))
    private SoundEvent enderio$placeSound(BlockItem item, BlockState state, Operation<SoundEvent> original,
        @Local(argsOnly = true) BlockPlaceContext context) {
        SoundEvent sound = FabricExtensions.placeSound(item, state, context.getLevel(), context.getClickedPos(),
            context.getPlayer());
        return sound != null ? sound : original.call(item, state);
    }
}
