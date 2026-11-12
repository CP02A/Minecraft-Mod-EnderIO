package com.enderio.core.platform.fabric.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * {@code PlatformClient#submitMultiLayerBlockModel} on Fabric (NeoForge: {@code submitMultiLayerBlockModel}, which
 * vanilla lacks). Vanilla submits block parts with one render type, like {@code BlockModelRenderState}: the
 * translucent block sheet if {@code translucent}, the cutout one otherwise. Quads coloured through
 * {@code PlatformClient#colorQuad} ({@link FabricQuads#colorOf}; vanilla quads have no vertex colours) are drawn as
 * custom geometry with that colour, the way vanilla's {@code BlockModelFeatureRenderer} draws quads; there is no
 * outline then.
 */
public final class FabricBlockModelSubmit {
    private static final Direction[] DIRECTIONS = Direction.values();

    private FabricBlockModelSubmit() {
    }

    public static void submit(SubmitNodeCollector collector, PoseStack poseStack, List<BlockStateModelPart> parts,
        boolean translucent, int[] tints, int lightCoords, int overlayCoords, int outlineColor) {
        RenderType renderType = translucent ? Sheets.translucentBlockItemSheet() : Sheets.cutoutBlockItemSheet();
        List<BlockStateModelPart> copy = List.copyOf(parts);
        if (!FabricQuads.hasColoredQuads() || !hasColoredQuad(copy)) {
            collector.submitBlockModel(poseStack, renderType, copy, tints, lightCoords, overlayCoords, outlineColor);
            return;
        }

        int[] tintsCopy = tints.clone();
        collector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
            QuadInstance instance = new QuadInstance();
            instance.setLightCoords(lightCoords);
            instance.setOverlayCoords(overlayCoords);
            for (BlockStateModelPart part : copy) {
                for (Direction direction : DIRECTIONS) {
                    putQuads(part.getQuads(direction), pose, instance, tintsCopy, buffer);
                }
                putQuads(part.getQuads(null), pose, instance, tintsCopy, buffer);
            }
        });
    }

    private static void putQuads(List<BakedQuad> quads, PoseStack.Pose pose, QuadInstance instance, int[] tints,
        VertexConsumer buffer) {
        for (BakedQuad quad : quads) {
            instance.setColor(quadColor(quad.materialInfo().tintIndex(), FabricQuads.colorOf(quad), tints));
            buffer.putBakedQuad(pose, quad, instance);
        }
    }

    /**
     * The ARGB colour a quad is drawn with: its tint layer (as vanilla, white without one) times its own colour.
     */
    public static int quadColor(int tintIndex, @Nullable Integer quadColor, int[] tints) {
        int tint = tintIndex != -1 && tintIndex < tints.length ? tints[tintIndex] : -1;
        return quadColor == null ? tint : ARGB.multiply(tint, quadColor);
    }

    private static boolean hasColoredQuad(List<BlockStateModelPart> parts) {
        for (BlockStateModelPart part : parts) {
            for (Direction direction : DIRECTIONS) {
                if (anyColored(part.getQuads(direction))) {
                    return true;
                }
            }
            if (anyColored(part.getQuads(null))) {
                return true;
            }
        }
        return false;
    }

    private static boolean anyColored(List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            if (FabricQuads.colorOf(quad) != null) {
                return true;
            }
        }
        return false;
    }
}
