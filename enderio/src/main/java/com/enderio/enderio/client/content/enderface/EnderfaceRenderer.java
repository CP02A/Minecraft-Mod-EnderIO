package com.enderio.enderio.client.content.enderface;

import com.enderio.enderio.api.travel.TravelRenderer;
import com.enderio.enderio.client.foundation.renderer.OutlineRendering;
import com.enderio.enderio.content.enderface.EnderfaceTravelTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Draws an enderface travel target as a glowing silhouette with a line box around it.
 */
public class EnderfaceRenderer implements TravelRenderer<EnderfaceTravelTarget> {

    @Override
    @Nullable
    public Submitter extract(EnderfaceTravelTarget travelData, ClientLevel level, Camera camera,
            double distanceSquared, boolean active, float partialTick) {
        int color = 0xFFFFFF;
        if (active) {
            color = ChatFormatting.GOLD.getColor() == null ? 0xFFFFFF : ChatFormatting.GOLD.getColor();
        }
        int argb = 0xFF000000 | color;

        BlockState blockState = level.getBlockState(travelData.pos());
        List<OutlineRendering.ColoredQuad> quads = OutlineRendering.blockQuads(blockState, level, travelData.pos())
                .stream()
                .map(quad -> new OutlineRendering.ColoredQuad(quad.quad(), argb))
                .toList();

        float lineWidth;
        if (distanceSquared > 85 * 85) {
            lineWidth = 1;
        } else if (distanceSquared > 38 * 38) {
            lineWidth = 3;
        } else {
            lineWidth = 5;
        }

        return (poseStack, collector, camera1) -> {
            OutlineRendering.submitQuads(poseStack, collector, quads);
            collector.submitShapeOutline(poseStack, Shapes.block(), RenderTypes.lines(), argb, lineWidth, false);
        };
    }
}
