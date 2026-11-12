package com.enderio.enderio.content.paint.item;

import com.enderio.enderio.platform.EnderIOServices;
import com.enderio.enderio.content.paint.PaintUtils;
import com.enderio.enderio.content.paint.block.entity.PaintedBlockEntity;
import com.enderio.enderio.init.EIODataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class PaintedBlockItem extends BlockItem {

    public PaintedBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected SoundEvent getPlaceSound(BlockState state, Level level, BlockPos pos, Player player) {
        return PaintUtils.getPlaceSound(state, level, pos, player, PaintedBlockItem.class)
            .orElseGet(() -> EnderIOServices.EXTENSIONS.getSoundType(state, level, pos, player).getPlaceSound());
    }

    // BlockItem#updateCustomBlockEntityTag is static in 26.3, so the paint is applied in the post-placement hook.
    @Override
    public void onBlockPlacedBy(BlockPlaceContext context, Level level, BlockPos pos, BlockState state,
            @Nullable Player placer, ItemStack stack) {
        var paintData = stack.get(EIODataComponents.BLOCK_PAINT);

        if (paintData == null) {
            // TODO: Log error?
            return;
        }

        BlockEntity blockentity = level.getBlockEntity(pos);
        if (blockentity instanceof PaintedBlockEntity singlePaintedBlockEntity) {
            singlePaintedBlockEntity.setPrimaryPaint(paintData.paint());
        }
    }
}
