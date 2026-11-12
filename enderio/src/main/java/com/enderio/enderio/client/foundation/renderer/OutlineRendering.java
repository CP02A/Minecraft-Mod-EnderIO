package com.enderio.enderio.client.foundation.renderer;

import com.enderio.core.platform.client.ClientServices;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws geometry only into the entity outline target, so it shows up as a glowing silhouette (also through walls).
 * Replaces the 1.21 {@code OutlineBuffer}/{@code OutlineRenderType}, which swapped the render target by hand.
 * <p>
 * Submissions with an outline render type end up in the outline feature phase, which also makes the level renderer
 * run the entity outline post effect for the frame.
 */
public final class OutlineRendering {
    private OutlineRendering() {
    }

    public record ColoredQuad(BakedQuad quad, int color) {
    }

    public static RenderType outlineType() {
        return RenderTypes.outline(TextureAtlas.LOCATION_BLOCKS);
    }

    /**
     * Collect the quads of a block model with their tint colours. Must be called on the main thread (level access).
     */
    public static List<ColoredQuad> blockQuads(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        BlockColors blockColors = minecraft.getBlockColors();

        List<BlockStateModelPart> parts = new ArrayList<>();
        ClientServices.CLIENT.collectParts(model, level, pos, state, RandomSource.create(42L), parts);

        List<ColoredQuad> quads = new ArrayList<>();
        for (BlockStateModelPart part : parts) {
            addQuads(quads, part.getQuads(null), state, level, pos, blockColors);
            for (Direction direction : Direction.values()) {
                addQuads(quads, part.getQuads(direction), state, level, pos, blockColors);
            }
        }

        return quads;
    }

    private static void addQuads(List<ColoredQuad> output, List<BakedQuad> quads, BlockState state,
            BlockAndTintGetter level, BlockPos pos, BlockColors blockColors) {
        for (BakedQuad quad : quads) {
            int color = 0xFFFFFFFF;
            int tintIndex = quad.materialInfo().tintIndex();
            if (tintIndex != -1) {
                BlockTintSource tintSource = blockColors.getTintSource(state, tintIndex);
                if (tintSource != null) {
                    color = 0xFF000000 | tintSource.colorInWorld(state, level, pos);
                }
            }
            output.add(new ColoredQuad(quad, color));
        }
    }

    public static void submitQuads(PoseStack poseStack, SubmitNodeCollector collector, List<ColoredQuad> quads) {
        if (quads.isEmpty()) {
            return;
        }

        collector.submitCustomGeometry(poseStack, outlineType(), (pose, buffer) -> {
            QuadInstance instance = new QuadInstance();
            instance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
            instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
            for (ColoredQuad quad : quads) {
                instance.setColor(quad.color());
                buffer.putBakedQuad(pose, quad.quad(), instance);
            }
        });
    }

    public static void submitQuads(PoseStack poseStack, SubmitNodeCollector collector, List<BakedQuad> quads, int color) {
        if (quads.isEmpty()) {
            return;
        }

        collector.submitCustomGeometry(poseStack, outlineType(), (pose, buffer) -> {
            QuadInstance instance = new QuadInstance();
            instance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
            instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
            instance.setColor(color);
            for (BakedQuad quad : quads) {
                buffer.putBakedQuad(pose, quad, instance);
            }
        });
    }
}
