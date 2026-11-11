package com.enderio.enderio.client.content.machines.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Renders a floating item above an obelisk that turns towards the camera.
 */
public class ObeliskBER implements BlockEntityRenderer<BlockEntity, ObeliskBER.RenderState> {

    private final Supplier<Item> supplier;
    private final ItemModelResolver itemModelResolver;

    public ObeliskBER(BlockEntityRendererProvider.Context context, Supplier<Item> itemSupplier) {
        this.supplier = itemSupplier;
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class RenderState extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float yaw;
        boolean isBlockItem;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public void extractRenderState(BlockEntity blockEntity, RenderState state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);

        ItemStack stack = new ItemStack(supplier.get());
        itemModelResolver.updateForTopItem(state.item, stack, ItemDisplayContext.GUI, blockEntity.getLevel(), null, 0);
        state.isBlockItem = stack.getItem() instanceof BlockItem;
        state.yaw = (float) (Mth.atan2(cameraPosition.z - blockEntity.getBlockPos().getZ() - 0.5D,
                cameraPosition.x - blockEntity.getBlockPos().getX() - 0.5D) * 180.0f / Math.PI + 90);
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (state.item.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5, 0.75, 0.5);
        poseStack.scale(0.5f, 0.5f, 0.5f);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw + 180));
        if (state.isBlockItem) { //Blocks are in iso, let's correct that
            poseStack.rotate(Axis.YP.rotationDegrees(45));
            poseStack.rotate(Axis.XP.rotationDegrees(-30));
            poseStack.scale(1.2f, 1.2f, 1.2f);
        }

        state.item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
