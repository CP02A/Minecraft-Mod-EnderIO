package com.enderio.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluid;
import com.enderio.core.client.fluid.FluidClientUtil;
import net.neoforged.neoforge.fluids.FluidStack;

public class FluidRendererUtil {

    public static void renderFluid(PoseStack.Pose pose, VertexConsumer consumer, FluidStack fluidStack,
        float fillAmount, int packedLight) {
        if (fluidStack.isEmpty()) return;

        Fluid fluid = fluidStack.getFluid();
        int color = FluidClientUtil.tint(fluidStack);
        // if (color == -1) color = 0xffffff;
        renderFluid(pose, consumer, fluid, fillAmount, color, packedLight);
    }

    public static void renderFluid(PoseStack.Pose pose, VertexConsumer consumer, Fluid fluid, float fillAmount,
        int color, int packedLight) {
        // Get fluid texture
        TextureAtlasSprite texture = FluidClientUtil.stillSprite(fluid);

        // Get sizes
        float fluidHeight = (14 * fillAmount) / 16.0f;
        float inset = 0.0625F;
        float faceSize = 14 / 16.0f;

        // Top
        RenderUtil.renderFace(Direction.UP, pose, consumer, texture, inset, inset, inset + fluidHeight, faceSize,
            faceSize, color, packedLight);

        // Sides
        RenderUtil.renderFace(Direction.SOUTH, pose, consumer, texture, inset, inset, inset, faceSize, fluidHeight,
            color, packedLight);
        RenderUtil.renderFace(Direction.NORTH, pose, consumer, texture, inset, inset, inset, faceSize, fluidHeight,
            color, packedLight);
        RenderUtil.renderFace(Direction.EAST, pose, consumer, texture, inset, inset, inset, faceSize, fluidHeight,
            color, packedLight);
        RenderUtil.renderFace(Direction.WEST, pose, consumer, texture, inset, inset, inset, faceSize, fluidHeight,
            color, packedLight);
    }
}
