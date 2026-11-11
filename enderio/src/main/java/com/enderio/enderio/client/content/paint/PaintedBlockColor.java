package com.enderio.enderio.client.content.paint;

import com.enderio.enderio.content.paint.block.PaintedBlock;
import com.enderio.enderio.content.paint.block.PaintedSlabBlock;
import com.enderio.enderio.content.paint.block.entity.PaintedBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tints painted blocks with the colours of their paint.
 * <p>
 * Since 26.x block tints are a list of {@link BlockTintSource}s indexed by tint index, so tint indices must be small
 * and non-negative. Painted quads keep the paint's tint index; quads of the bottom half of a slab are moved up by
 * {@link #TINT_OFFSET} so they can use the other paint.
 */
public final class PaintedBlockColor {
    public static final int TINT_OFFSET = 8;

    private PaintedBlockColor() {
    }

    public static int moveTintIndex(int original) {
        return original + TINT_OFFSET;
    }

    public static int unmoveTintIndex(int index) {
        return index >= TINT_OFFSET ? index - TINT_OFFSET : index;
    }

    public static List<BlockTintSource> tintSources() {
        List<BlockTintSource> sources = new ArrayList<>(TINT_OFFSET * 2);
        for (int i = 0; i < TINT_OFFSET * 2; i++) {
            sources.add(new PaintTint(i));
        }
        return sources;
    }

    private record PaintTint(int tintIndex) implements BlockTintSource {
        @Override
        public int color(BlockState state) {
            return -1;
        }

        // TODO: Buggy on the sides of blocks. (Grass)
        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof PaintedBlockEntity paintedBlockEntity) {
                Optional<Block> paint = paintedBlockEntity.getPrimaryPaint();
                if (state.getBlock() instanceof PaintedSlabBlock && tintIndex < TINT_OFFSET) {
                    paint = paintedBlockEntity.getSecondaryPaint();
                }

                BlockState paintState = paint.orElse(PaintedBlock.DEFAULT_PAINT).defaultBlockState();
                BlockTintSource source = Minecraft.getInstance().getBlockColors().getTintSource(paintState, unmoveTintIndex(tintIndex));
                if (source != null) {
                    return source.colorInWorld(paintState, level, pos);
                }
            }

            return -1;
        }
    }
}
