package com.enderio.enderio.client.content.conduits;

import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.platform.client.PlatformClient;
import com.enderio.enderio.client.content.conduits.model.facades.ClientFacadeVisibility;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Outlines only the conduit (or connection) under the cursor instead of the whole bundle shape.
 */
public class ConduitHighlightEvent {

    public static void register() {
        ClientServices.CLIENT.registerBlockOutlineRenderer(ConduitHighlightEvent::highlight);
    }

    @Nullable
    private static PlatformClient.BlockOutlineSubmitter highlight(ClientLevel level, BlockPos pos,
            BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity conduit)) {
            return null;
        }

        // Use standard block highlights for facades.
        if (conduit.hasFacade() && ClientFacadeVisibility.areFacadesVisible()) {
            return null;
        }

        // If the conduit is bugged, don't do this.
        if (conduit.isEmpty()) {
            return null;
        }

        VoxelShape shape = conduit.getShape().getShapeFromHit(pos, hitResult);
        float lineWidth = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        return (state, collector, poseStack, levelRenderState) -> {
            Vec3 camPos = levelRenderState.cameraRenderState.pos;
            poseStack.pushPose();
            poseStack.translate(pos.getX() - camPos.x, pos.getY() - camPos.y, pos.getZ() - camPos.z);
            collector.submitShapeOutline(poseStack, shape, RenderTypes.linesTranslucent(), ARGB.black(102), lineWidth,
                    state.isTranslucent());
            poseStack.popPose();
            return true;
        };
    }
}
