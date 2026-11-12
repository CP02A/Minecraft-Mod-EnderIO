package com.enderio.enderio.client.foundation.renderer;

import com.enderio.core.platform.client.ClientServices;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.enderio.enderio.client.foundation.model.Quads;

import java.util.ArrayList;
import java.util.List;

/**
 * GUI picture-in-picture state rendering a few world blocks (and their block entities) with a rotation, used by the
 * IO config overlay and the enderface screen. Rendered by {@link BlockSceneRenderer}.
 * Replaces the 1.21 approach of drawing block models directly into the GUI's buffer source.
 *
 * @param rotation rotation applied around the scene origin
 * @param elements things to draw, positioned relative to the scene origin (in blocks)
 * @param scale    pixels per block
 */
public record BlockSceneRenderState(List<Element> elements, Quaternionf rotation, int x0, int y0, int x1, int y1,
        float scale, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds)
        implements PictureInPictureRenderState {

    public BlockSceneRenderState(List<Element> elements, Quaternionf rotation, int x0, int y0, int x1, int y1,
            float scale, @Nullable ScreenRectangle scissorArea) {
        this(elements, rotation, x0, y0, x1, y1, scale, scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
    }

    @FunctionalInterface
    public interface Element {
        void submit(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera);
    }

    private static final int[] NO_TINTS = new int[0];

    /**
     * Extract a world block (model and block entity) at {@code offset} relative to the scene origin.
     *
     * @param ghostAlpha if below 255, the block model is drawn translucent with this alpha.
     */
    public static void extractBlock(List<Element> output, ClientLevel level, BlockPos pos, Vector3f offset, int ghostAlpha,
            float partialTick) {
        extractBlock(output, level, pos, offset, ghostAlpha, partialTick, true);
    }

    /**
     * Extract a world block (model, fluid and optionally its block entity) at {@code offset} relative to the scene
     * origin. Scenes that cache the static part extract block entities each frame with
     * {@link #extractBlockEntityAt}, so their animations keep running.
     *
     * @param ghostAlpha        if below 255, the block model is drawn translucent with this alpha (no fluid, no block
     *                          entity).
     * @param withBlockEntity   whether to include the block entity
     */
    public static void extractBlock(List<Element> output, ClientLevel level, BlockPos pos, Vector3f offset, int ghostAlpha,
            float partialTick, boolean withBlockEntity) {
        BlockState state = level.getBlockState(pos);
        FluidState fluidState = state.getFluidState();
        if (!fluidState.isEmpty() && ghostAlpha >= 255) {
            // Fluids have no block model (liquid blocks are invisible); tessellate them like chunk meshing does.
            RecordedFluidGeometry fluid = RecordedFluidGeometry.tessellate(level, pos, state, fluidState);
            if (fluid != null) {
                output.add((poseStack, collector, camera) -> {
                    poseStack.pushPose();
                    poseStack.translate(offset.x(), offset.y(), offset.z());
                    collector.submitCustomGeometry(poseStack, EIORenderTypes.blockTranslucent(), fluid::replay);
                    poseStack.popPose();
                });
            }
        }

        if (state.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        if (state.getRenderShape() == RenderShape.MODEL) {
            ClientServices.CLIENT.collectParts(model, level, pos, state, RandomSource.create(state.getSeed(pos)), parts);
        }

        int[] tints = tintsFor(state, level, pos);
        boolean translucent = ghostAlpha < 255 || ClientServices.CLIENT.hasMaterialFlag(model, level, pos, state, BakedQuad.FLAG_TRANSLUCENT);
        List<BlockStateModelPart> finalParts = ghostAlpha < 255 ? ghost(parts, ghostAlpha) : parts;

        Element blockEntity = null;
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null && ghostAlpha >= 255 && withBlockEntity) {
            blockEntity = extractBlockEntity(be, partialTick);
        }

        Element beElement = blockEntity;
        output.add((poseStack, collector, camera) -> {
            poseStack.pushPose();
            poseStack.translate(offset.x(), offset.y(), offset.z());
            if (!finalParts.isEmpty()) {
                ClientServices.CLIENT.submitMultiLayerBlockModel(collector, poseStack, finalParts, translucent, tints,
                        net.minecraft.util.LightCoordsUtil.FULL_BRIGHT,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
            }
            if (beElement != null) {
                beElement.submit(poseStack, collector, camera);
            }
            poseStack.popPose();
        });
    }

    /** Extract only the block entity at {@code pos} (if it has a renderer). */
    public static void extractBlockEntityAt(List<Element> output, ClientLevel level, BlockPos pos, Vector3f offset,
            float partialTick) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return;
        }

        Element element = extractBlockEntity(be, partialTick);
        if (element != null) {
            output.add((poseStack, collector, camera) -> {
                poseStack.pushPose();
                poseStack.translate(offset.x(), offset.y(), offset.z());
                element.submit(poseStack, collector, camera);
                poseStack.popPose();
            });
        }
    }

    private static int[] tintsFor(BlockState state, ClientLevel level, BlockPos pos) {
        var sources = Minecraft.getInstance().getBlockColors().getTintSources(state);
        if (sources.isEmpty()) {
            return NO_TINTS;
        }

        int[] tints = new int[sources.size()];
        for (int i = 0; i < tints.length; i++) {
            tints[i] = 0xFF000000 | sources.get(i).colorInWorld(state, level, pos);
        }
        return tints;
    }

    private static List<BlockStateModelPart> ghost(List<BlockStateModelPart> parts, int alpha) {
        Quads.Transform transform = Quads.color((alpha << 24) | 0xFFFFFF)
                .andThen(quad -> Quads.withMaterial(quad, Quads.withLayer(quad.materialInfo(), ChunkSectionLayer.TRANSLUCENT)));
        List<BlockStateModelPart> result = new ArrayList<>(parts.size());
        for (BlockStateModelPart part : parts) {
            QuadCollection.Builder builder = new QuadCollection.Builder();
            transform.process(part.getQuads(null)).forEach(builder::addUnculledFace);
            for (Direction side : Direction.values()) {
                for (BakedQuad quad : transform.process(part.getQuads(side))) {
                    builder.addCulledFace(side, quad);
                }
            }
            result.add(new SimpleModelWrapper(builder.build(), part.useAmbientOcclusion(), part.particleMaterial()));
        }
        return result;
    }

    @Nullable
    private static <E extends BlockEntity, S extends BlockEntityRenderState> Element extractBlockEntity(E blockEntity,
            float partialTick) {
        BlockEntityRenderer<E, S> renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(blockEntity);
        if (renderer == null) {
            return null;
        }

        S state = renderer.createRenderState();
        renderer.extractRenderState(blockEntity, state, partialTick, Vec3.atCenterOf(blockEntity.getBlockPos()), null);
        state.lightCoords = net.minecraft.util.LightCoordsUtil.FULL_BRIGHT;
        return (poseStack, collector, camera) -> renderer.submit(state, poseStack, collector, camera);
    }
}
