package com.enderio.enderio.client.content.misc_blocks;

import com.enderio.enderio.foundation.block.entity.EnderSkullBlockEntity;
import com.enderio.enderio.init.EIOBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class EnderSkullRenderer implements BlockEntityRenderer<EnderSkullBlockEntity, EnderSkullRenderer.RenderState> {

    public static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/enderman/enderman.png");
    public static final RenderType RENDERTYPE = RenderTypes.entityCutoutZOffset(TEXTURE);
    public static final ModelLayerLocation ENDER_SKULL = new ModelLayerLocation(Identifier.withDefaultNamespace("enderman_head"), "main");

    private final EnderSkullModel skullmodelbase;

    public EnderSkullRenderer(BlockEntityRendererProvider.Context context) {
        skullmodelbase = new EnderSkullModel(context.entityModelSet().bakeLayer(ENDER_SKULL));
    }

    public static class RenderState extends BlockEntityRenderState {
        @Nullable
        Direction wallDirection;
        float yRot;
        float animation;
        boolean active;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public void extractRenderState(EnderSkullBlockEntity blockEntity, RenderState state, float partialTicks,
            Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);

        float animation = blockEntity.getAnimation(partialTicks);
        BlockState blockstate = blockEntity.getBlockState();
        boolean isWall = blockstate.getBlock() instanceof WallSkullBlock;
        Direction direction = isWall ? blockstate.getValue(WallSkullBlock.FACING) : null;
        int segment = isWall ? RotationSegment.convertToSegment(direction.getOpposite()) : blockstate.getValue(SkullBlock.ROTATION);
        float yRot = RotationSegment.convertToDegrees(segment);

        boolean active = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            Vec3 position = player.position();
            HitResult hitResult = player.pick(10D, 0.0f, false); //I would rather not do this every frame, but I don't see how.
            if (hitResult instanceof BlockHitResult blockHitResult && player.level().getBlockEntity(blockHitResult.getBlockPos()) == blockEntity) {
                blockEntity.setAnimation(30.0f);
                animation = 30.0f;
            }
            if (animation > 0) {
                active = true;
                yRot = (float) (Mth.atan2(position.z - blockEntity.getBlockPos().getZ() - 0.5D, position.x - blockEntity.getBlockPos().getX() - 0.5D) * 180.0f / Math.PI + 90);
                yRot += (float) (player.getRandom().nextGaussian() * 2);
                int rotation = RotationSegment.convertToSegment(yRot);
                if (player.level().getBlockEntity(blockEntity.getBlockPos()) == blockEntity && blockstate.is(EIOBlocks.ENDERMAN_HEAD.get())) {
                    player.level().setBlock(blockEntity.getBlockPos(), blockstate.setValue(SkullBlock.ROTATION, rotation), 3);
                }
            }
        }

        state.wallDirection = direction;
        state.yRot = yRot;
        state.animation = animation;
        state.active = active;
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        poseStack.pushPose();
        Direction direction = state.wallDirection;
        if (direction == null) {
            poseStack.translate(0.5F, 0.0F, 0.5F);
        } else {
            poseStack.translate(0.5F - direction.getStepX() * 0.25F, 0.25F, 0.5F - direction.getStepZ() * 0.25F);
        }
        poseStack.scale(-1.0F, -1.0F, 1.0F);

        EnderSkullModel.State modelState = new EnderSkullModel.State();
        modelState.animationPos = state.animation;
        modelState.yRot = state.yRot;
        modelState.active = state.active;
        submitNodeCollector.submitModel(skullmodelbase, modelState, poseStack, RENDERTYPE, state.lightCoords,
                OverlayTexture.NO_OVERLAY, 0);
        if (state.breakProgress != null) {
            submitNodeCollector.order(1)
                    .submitCrumblingOverlay(skullmodelbase, modelState, poseStack, RENDERTYPE, state.lightCoords,
                            OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
        }
        poseStack.popPose();
    }

    public static class EnderSkullModel extends SkullModelBase {
        private final ModelPart head;
        private final ModelPart hat;

        public static class State extends SkullModelBase.State {
            public boolean active;
        }

        public EnderSkullModel(ModelPart root) {
            super(root);
            head = root.getChild("head");
            hat = root.getChild("hat");
        }

        public static MeshDefinition createHeadModel() {
            MeshDefinition meshdefinition = new MeshDefinition();
            PartDefinition partdefinition = meshdefinition.getRoot();
            partdefinition.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(0, 16).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(-0.5F)), PartPose.ZERO);
            partdefinition.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.ZERO);
            return meshdefinition;
        }

        public static LayerDefinition createMobHeadLayer() {
            MeshDefinition meshdefinition = createHeadModel();
            return LayerDefinition.create(meshdefinition, 64, 32);
        }

        @Override
        public void setupAnim(SkullModelBase.State state) {
            super.setupAnim(state);
            this.head.yRot = state.yRot * ((float)Math.PI / 180F);
            this.head.xRot = state.xRot * ((float)Math.PI / 180F);
            this.hat.yRot = head.yRot;
            this.hat.xRot = head.xRot;
            this.head.y = 0;
            if (state instanceof State enderState && enderState.active) {
                this.head.y = -5f;
            }
        }
    }
}
