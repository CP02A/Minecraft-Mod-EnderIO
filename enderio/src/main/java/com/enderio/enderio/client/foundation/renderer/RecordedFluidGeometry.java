package com.enderio.enderio.client.foundation.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * Fluid geometry of one block, tessellated by vanilla's {@link FluidRenderer} (the same code chunk meshing uses) and
 * replayed later into any vertex consumer. Used to draw fluids in world-in-GUI scenes, where fluid blocks have no
 * block model.
 */
final class RecordedFluidGeometry implements VertexConsumer {

    private final float sectionX;
    private final float sectionY;
    private final float sectionZ;

    private final FloatArrayList positions = new FloatArrayList();
    private final FloatArrayList uvs = new FloatArrayList();
    private final IntArrayList colors = new IntArrayList();

    private RecordedFluidGeometry(BlockPos pos) {
        // The fluid renderer writes section-relative positions.
        sectionX = SectionPos.sectionRelative(pos.getX());
        sectionY = SectionPos.sectionRelative(pos.getY());
        sectionZ = SectionPos.sectionRelative(pos.getZ());
    }

    /** @return the fluid's geometry relative to the block's corner, or {@code null} if no face is visible */
    @Nullable
    static RecordedFluidGeometry tessellate(ClientLevel level, BlockPos pos, BlockState state, FluidState fluidState) {
        RecordedFluidGeometry geometry = new RecordedFluidGeometry(pos);
        new FluidRenderer(Minecraft.getInstance().getModelManager().getFluidStateModelSet())
                .tesselate(level, pos, layer -> geometry, state, fluidState);
        return geometry.colors.isEmpty() ? null : geometry;
    }

    void replay(PoseStack.Pose pose, VertexConsumer consumer) {
        for (int i = 0; i < colors.size(); i++) {
            consumer.addVertex(pose, positions.getFloat(i * 3), positions.getFloat(i * 3 + 1), positions.getFloat(i * 3 + 2))
                    .setColor(colors.getInt(i))
                    .setUv(uvs.getFloat(i * 2), uvs.getFloat(i * 2 + 1))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT)
                    .setNormal(pose, 0, 1, 0);
        }
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        positions.add(x - sectionX);
        positions.add(y - sectionY);
        positions.add(z - sectionZ);
        colors.add(-1);
        uvs.add(0);
        uvs.add(0);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        return setColor((a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF);
    }

    @Override
    public VertexConsumer setColor(int color) {
        colors.set(colors.size() - 1, color);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        uvs.set(uvs.size() - 2, u);
        uvs.set(uvs.size() - 1, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setUv3(float u, float v) {
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        return this;
    }
}
