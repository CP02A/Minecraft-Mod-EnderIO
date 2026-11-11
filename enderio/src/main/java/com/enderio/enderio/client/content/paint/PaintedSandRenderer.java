package com.enderio.enderio.client.content.paint;

import com.enderio.enderio.content.paint.PaintedSandEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.FallingBlockRenderer;
import net.minecraft.client.renderer.entity.state.FallingBlockRenderState;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;

/**
 * Falling painted sand renders as its paint.
 */
public class PaintedSandRenderer extends FallingBlockRenderer {
    public PaintedSandRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void extractRenderState(FallingBlockEntity entity, FallingBlockRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        Block paintBlock = entity instanceof PaintedSandEntity paintedSandEntity ? paintedSandEntity.getPaint() : null;
        if (paintBlock != null) {
            state.movingBlockRenderState.blockState = paintBlock.defaultBlockState();
        }
    }
}
