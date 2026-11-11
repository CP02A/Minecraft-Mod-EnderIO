package com.enderio.enderio.client.content.travel;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.travel.TravelRenderer;
import com.enderio.enderio.client.foundation.renderer.OutlineRendering;
import com.enderio.enderio.compat.ModCompatHelper;
import com.enderio.enderio.config.base.BaseConfig;
import com.enderio.enderio.content.travel.travel_anchor.AnchorTravelTarget;
import com.enderio.enderio.content.travel.travel_anchor.PaintedTravelAnchorBlockEntity;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Draws travel anchors as glowing silhouettes (entity outline target), with an optional item icon and name.
 */
public class TravelAnchorRenderer implements TravelRenderer<AnchorTravelTarget> {

    public static final net.minecraft.resources.Identifier BACKDROP_MODEL_ID = EnderIO.rl("block/travel_anchor_backdrop");
    public static final StandaloneModelKey<BlockStateModelPart> BACKDROP_MODEL = new StandaloneModelKey<>(
            BACKDROP_MODEL_ID::toString);

    private static List<BakedQuad> backdropQuads() {
        BlockStateModelPart part = Minecraft.getInstance().getModelManager().getStandaloneModel(BACKDROP_MODEL);
        if (part == null) {
            return List.of();
        }

        List<BakedQuad> quads = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            // Should be exactly 1 quad per direction
            quads.addAll(part.getQuads(dir));
        }
        return quads;
    }

    @Override
    @Nullable
    public Submitter extract(AnchorTravelTarget travelData, ClientLevel level, Camera camera, double distanceSquared,
            boolean active, float partialTick) {
        if (!travelData.isVisible()) {
            return null;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Vec3 cameraPos = camera.position();
        Vec3 offsetToCamera = Vec3.atCenterOf(travelData.pos()).vectorTo(cameraPos);
        Vec3 towardsCamera = offsetToCamera.normalize();
        double distanceToCamera = offsetToCamera.length();

        double anchorScaleD = (float) Math.sqrt(distanceToCamera);
        if (active) {
            anchorScaleD = anchorScaleD * 1.3;
        }
        anchorScaleD = anchorScaleD * (Math.sin(Math.toRadians(minecraft.options.fov().get() / 4d)));
        float anchorScale = (float) Math.max(anchorScaleD, 1.0F);

        int outlineColor = ARGB.color(255,
            Integer.parseInt(active ? BaseConfig.CLIENT.ANCHORS_ACTIVE_COLOR.get() : BaseConfig.CLIENT.ANCHORS_BACKGROUND_COLOR.get(), 16));
        int textColor = ARGB.color(255,
            Integer.parseInt(active ? BaseConfig.CLIENT.ANCHORS_ACTIVE_COLOR.get() : "FFFFFF", 16));

        Block iconBlock = Block.byItem(travelData.icon());

        BlockState blockState;
        boolean iconIsFullBlock = false;

        if (iconBlock != Blocks.AIR && BaseConfig.CLIENT.ANCHORS_USE_ICON_AS_BLOCK.get()) {
            blockState = iconBlock.defaultBlockState();
            iconIsFullBlock = Block.isShapeFullBlock(blockState.getOcclusionShape());
        } else {
            blockState = level.getBlockState(travelData.pos());

            if (level.getBlockEntity(travelData.pos()) instanceof PaintedTravelAnchorBlockEntity paintedTravelAnchorBlock) {
                Optional<Block> paint = paintedTravelAnchorBlock.getPrimaryPaint();

                if (paint.isPresent()) {
                    blockState = paint.get().defaultBlockState();
                }
            }
        }

        boolean hasIcon = !(travelData.icon() == Items.AIR || iconIsFullBlock);

        // Block model quads, tinted like in the world.
        List<OutlineRendering.ColoredQuad> blockQuads = hasIcon ? List.of()
                : OutlineRendering.blockQuads(blockState, level, travelData.pos());

        ItemStackRenderState iconState = null;
        if (hasIcon) {
            iconState = new ItemStackRenderState();
            ItemStack stack = travelData.icon().getDefaultInstance();
            minecraft.getItemModelResolver().updateForTopItem(iconState, stack, ItemDisplayContext.GUI, level, null, 0);
        }

        // Icon orientation, facing the camera.
        Vector3f upDir = new Vec3(0, 1, 0)
            .xRot(-camera.xRot() * ((float) Math.PI / 180F))
            .yRot(-camera.yRot() * ((float) Math.PI / 180F))
            .toVector3f();
        Vector3f direction = towardsCamera.toVector3f();
        Quaternionf iconRotation = new Quaternionf().lookAlong(direction.x(), direction.y(), direction.z(), upDir.x(), upDir.y(), upDir.z()).invert();
        Quaternionf textRotation = Axis.YN.rotationDegrees(camera.yRot()).mul(Axis.XP.rotationDegrees(camera.xRot()));

        String name = travelData.name().trim();
        Component textComponent = name.isEmpty() ? null : Component.literal(name);
        float textOpacitySetting = minecraft.options.getBackgroundOpacity(0.5f);
        int textBg = (int) (textOpacitySetting * 255) << 24;
        boolean iris = ModCompatHelper.hasIris();

        List<BakedQuad> backdrop = backdropQuads();
        ItemStackRenderState icon = iconState;
        boolean iconMode = hasIcon;

        return (poseStack, collector, cameraState) -> {
            int packedLight = LightCoordsUtil.pack(15, 15);

            poseStack.pushPose();
            poseStack.translate(0.5, 0.5, 0.5);
            poseStack.scale(anchorScale, anchorScale, anchorScale);
            poseStack.translate(-0.5, -0.5, -0.5);

            if (!iconMode) {
                // Render Model
                OutlineRendering.submitQuads(poseStack, collector, blockQuads);

                // Render outline block
                poseStack.pushPose();
                float outlineSize = active ? 0.2F : 0.15F;
                float scale = 1F + 2 * outlineSize;
                Vec3 offset = towardsCamera.scale(-scale).subtract(outlineSize, outlineSize, outlineSize);

                poseStack.translate(offset.x, offset.y, offset.z);
                poseStack.scale(scale, scale, scale);
                OutlineRendering.submitQuads(poseStack, collector, backdrop, outlineColor);
                poseStack.popPose();
            } else {
                // Render Icon
                poseStack.pushPose();
                Vec3 offset = towardsCamera.scale(0.9);
                poseStack.translate(offset.x() + 0.5, offset.y() + 0.5, offset.z() + 0.5);
                poseStack.rotate(iconRotation);
                float s = active ? 1.3F : 1.0F;
                poseStack.scale(-s, s, -s);

                icon.submit(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, outlineColor);

                float backdropScale = 1.5F;
                poseStack.scale(backdropScale, backdropScale, backdropScale);
                poseStack.translate(-0.5, -0.5, -2);
                poseStack.rotateAround(Axis.ZN.rotationDegrees(45), 0.5F, 0.5F, 0.5F);
                OutlineRendering.submitQuads(poseStack, collector, backdrop, outlineColor);
                poseStack.popPose();
            }

            if (textComponent != null) {
                // Render Text
                poseStack.pushPose();
                Font font = Minecraft.getInstance().font;
                int lineHeight = font.lineHeight;
                double scale = 0.1;
                double textOffsetY = scale * lineHeight + 1.25;
                if (iconMode && active) {
                    textOffsetY += 0.15;
                }

                poseStack.translate(0.5, 0.5, 0.5);
                poseStack.rotate(textRotation);
                poseStack.translate(0, textOffsetY, 0);
                float s = (float) scale;
                poseStack.scale(-s, -s, s);

                float halfWidth = (float) (-font.width(textComponent) / 2);
                var mode1 = Font.DisplayMode.SEE_THROUGH;
                var mode2 = Font.DisplayMode.NORMAL;
                int textBg1 = textBg;
                int textBg2 = 0;

                if (iris) {
                    // required for text to render correctly, possibly an Iris bug
                    var _m = mode1;
                    mode1 = mode2;
                    mode2 = _m;

                    int _t = textBg1;
                    textBg1 = textBg2;
                    textBg2 = _t;
                }

                collector.submitText(poseStack, halfWidth, 0, textComponent.getVisualOrderText(), false, mode1,
                        packedLight, textColor, textBg1, 0);
                collector.submitText(poseStack, halfWidth, 0, textComponent.getVisualOrderText(), false, mode2,
                        packedLight, textColor, textBg2, 0);
                poseStack.popPose();
            }

            poseStack.popPose();
        };
    }
}
