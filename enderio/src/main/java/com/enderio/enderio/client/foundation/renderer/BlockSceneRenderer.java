package com.enderio.enderio.client.foundation.renderer;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/**
 * Renders a {@link BlockSceneRenderState} into a GUI texture. The scene origin is the centre of the area.
 */
public class BlockSceneRenderer extends PictureInPictureRenderer<BlockSceneRenderState> {

    @Override
    public Class<BlockSceneRenderState> getRenderStateClass() {
        return BlockSceneRenderState.class;
    }

    @Override
    protected void renderToTexture(BlockSceneRenderState renderState, PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector) {
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_FLAT);
        // The rotation includes the flip from GUI (y down) to world (y up) coordinates.
        poseStack.rotate(renderState.rotation());

        CameraRenderState camera = new CameraRenderState();
        for (BlockSceneRenderState.Element element : renderState.elements()) {
            element.submit(poseStack, submitNodeCollector, camera);
        }
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "enderio block scene";
    }
}
