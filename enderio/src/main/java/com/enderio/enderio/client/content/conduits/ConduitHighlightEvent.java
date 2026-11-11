package com.enderio.enderio.client.content.conduits;

import com.enderio.enderio.client.content.conduits.model.facades.ClientFacadeVisibility;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

/**
 * Outlines only the conduit (or connection) under the cursor instead of the whole bundle shape.
 */
@EventBusSubscriber(value = Dist.CLIENT)
public class ConduitHighlightEvent {

    @SubscribeEvent
    public static void highlight(ExtractBlockOutlineRenderStateEvent event) {
        if (!(event.getLevel().getBlockEntity(event.getBlockPos()) instanceof ConduitBundleBlockEntity conduit)) {
            return;
        }

        // Use standard block highlights for facades.
        if (conduit.hasFacade() && ClientFacadeVisibility.areFacadesVisible()) {
            return;
        }

        // If the conduit is bugged, don't do this.
        if (conduit.isEmpty()) {
            return;
        }

        BlockPos pos = event.getBlockPos();
        VoxelShape shape = conduit.getShape().getShapeFromHit(pos, event.getHitResult());
        float lineWidth = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        event.addCustomRenderer((state, collector, poseStack, levelRenderState) -> {
            Vec3 camPos = levelRenderState.cameraRenderState.pos;
            poseStack.pushPose();
            poseStack.translate(pos.getX() - camPos.x, pos.getY() - camPos.y, pos.getZ() - camPos.z);
            collector.submitShapeOutline(poseStack, shape, RenderTypes.linesTranslucent(), ARGB.black(102), lineWidth,
                    state.isTranslucent());
            poseStack.popPose();
            return true;
        });
    }
}
