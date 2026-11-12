package com.enderio.enderio.content.paint.block;

import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.content.paint.block.entity.PaintedBlockEntity;
import com.enderio.enderio.init.EIODataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * A block that looks (and sounds, and feels) like the block it is painted with.
 * <p>
 * Friction, sound type, fluid overlay and face culling follow the paint through loader block hooks that take the
 * position: NeoForge {@code IBlockExtension} overrides added by
 * {@code platform.neoforge.mixin.PaintedBlockExtensionMixin}. Fabric has no such hooks; it needs Ender IO mixins
 * (entity friction and step/place sounds query {@link #getPaintState}).
 */
public interface PaintedBlock {

    //sane default (definitely not air)
    Block DEFAULT_PAINT = Blocks.OAK_PLANKS;

    default BlockState getPaintState(BlockGetter level, BlockPos pos) {
        return getPaint(level, pos).defaultBlockState();
    }

    default Block getPaint(BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof PaintedBlockEntity paintedBlockEntity) {
            Optional<Block> block = paintedBlockEntity.getPrimaryPaint();

            if (block.isPresent() && !(block.get() instanceof PaintedBlock)) {
                return block.get();
            }
        }

        return DEFAULT_PAINT;
    }

    default ItemStack getPaintedStack(BlockGetter level, BlockPos pos, ItemLike itemLike) {
        ItemStack stack = new ItemStack(itemLike);
        stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(getPaint(level, pos)));
        return stack;
    }
}
