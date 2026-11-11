package com.enderio.enderio.client.content.machines.renderer.blockentity;

import com.enderio.core.client.FluidRendererUtil;
import com.enderio.enderio.client.foundation.renderer.EIORenderTypes;
import com.enderio.enderio.foundation.io.fluid.MachineFluidTank;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * Renders the fluid contents of a tank as a box inset by one pixel.
 */
public abstract class FluidContentsBER<T extends BlockEntity> implements BlockEntityRenderer<T, FluidContentsBER.RenderState> {

    public static class RenderState extends BlockEntityRenderState {
        FluidStack fluid = FluidStack.EMPTY;
        float fillRatio;
    }

    protected abstract MachineFluidTank getTank(T blockEntity);

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public void extractRenderState(T blockEntity, RenderState state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        MachineFluidTank tank = getTank(blockEntity);
        state.fluid = tank.getFluid().copy();
        state.fillRatio = tank.getCapacity() > 0 ? tank.getFluidAmount() / (float) tank.getCapacity() : 0;
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        // Don't waste time if there's no fluid.
        if (state.fluid.isEmpty()) {
            return;
        }

        FluidStack fluid = state.fluid;
        float fillRatio = state.fillRatio;
        int light = state.lightCoords;
        submitNodeCollector.submitCustomGeometry(poseStack, EIORenderTypes.blockTranslucent(),
                (pose, buffer) -> FluidRendererUtil.renderFluid(pose, buffer, fluid, fillRatio, light));
    }
}
