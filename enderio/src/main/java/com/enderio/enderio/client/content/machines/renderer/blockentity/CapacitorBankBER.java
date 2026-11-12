package com.enderio.enderio.client.content.machines.renderer.blockentity;

import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.client.RenderUtil;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.client.foundation.ClientSprites;
import com.enderio.enderio.client.foundation.renderer.EIORenderTypes;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlockEntity;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankManager;
import com.enderio.enderio.content.machines.capacitor_bank.DisplayMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the energy bars and IO displays on capacitor bank faces.
 * <p>
 * All level access (neighbouring banks, light, synced bank data) happens in {@link #extractRenderState}; the render
 * state only keeps a list of prepared draw operations which {@link #submit} replays.
 */
public class CapacitorBankBER implements BlockEntityRenderer<CapacitorBankBlockEntity, CapacitorBankBER.RenderState> {

    private static final Identifier FULL_BAR = EnderIO.rl("block/capacitor_additionals/capacitor_bank_bar_full");
    private static final Identifier END_BAR = EnderIO.rl("block/capacitor_additionals/capacitor_bank_bar_end");
    private static final Identifier ENERGY_BAR = EnderIO.rl("block/capacitor_additionals/capacitor_bank_bar_energy");

    private static final Identifier IO_1X1 = EnderIO.rl("block/capacitor_additionals/1x1_full");
    private static final Identifier IO_FULL = EnderIO.rl("block/capacitor_additionals/full");

    private static final Direction[] HORIZONTAL_DIRECTIONS = new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    public static class RenderState extends BlockEntityRenderState {
        final List<DrawOp> ops = new ArrayList<>();
    }

    @FunctionalInterface
    interface DrawOp {
        void submit(PoseStack poseStack, SubmitNodeCollector collector);
    }

    public CapacitorBankBER(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public void extractRenderState(CapacitorBankBlockEntity blockEntity, RenderState state, float partialTicks,
            Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.ops.clear();

        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        for (Direction direction : HORIZONTAL_DIRECTIONS) {
            BlockPos facingPos = blockEntity.getBlockPos().relative(direction);
            if (ClientServices.CLIENT.shouldRenderFace(level, blockEntity.getBlockPos(), blockEntity.getBlockState(),
                    level.getBlockState(facingPos), direction)) {
                DisplayMode mode = blockEntity.getDisplayMode(direction);
                if (mode == DisplayMode.BAR) {
                    extractBar(blockEntity, state.ops, direction);
                }
                if (mode == DisplayMode.IO) {
                    extractIO(blockEntity, level, state.ops, direction);
                }
            }
        }
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        for (DrawOp op : state.ops) {
            op.submit(poseStack, submitNodeCollector);
        }
    }

    private static void extractBar(CapacitorBankBlockEntity blockEntity, List<DrawOp> ops, Direction facing) {
        if (getDisplayModeRelative(blockEntity, facing, new Vector2i(0,-1)) == DisplayMode.BAR) {
            return;
        }
        int length = 1;
        //some random limit
        while(length < 16) {
            if (getDisplayModeRelative(blockEntity, facing, new Vector2i(0, length)) == DisplayMode.BAR) {
                length++;
            } else {
                break;
            }
        }

        final int barLength = length;
        CapacitorBankManager.CapacitorSyncData data = CapacitorBankManager.getData(blockEntity.getUuid());
        final int totalFilledPixels;
        if (data != null && data.capacity() > 0) {
            float f = data.storedEnergy() / (float) data.capacity();
            totalFilledPixels = Math.round(f * (10 + (length-1)*16));
        } else {
            totalFilledPixels = -1;
        }

        ops.add((poseStack, collector) -> collector.submitCustomGeometry(poseStack, EIORenderTypes.blockCutout(), (pose, buffer) -> {
            PoseStack local = new PoseStack();
            local.last().set(pose);
            for (int i = 0; i < barLength; i++) {
                local.pushPose();
                local.translate(0, -i, 0);
                PoseStack.Pose last = local.last();
                renderTopHalf(last, buffer, facing, i == 0);
                renderBottomHalf(last, buffer, facing, i == barLength - 1);
                local.popPose();
            }

            int filledPixels = totalFilledPixels;
            if (filledPixels < 0) {
                return;
            }

            for (int i = barLength - 1; i >= 0; i--) {
                if (filledPixels <= 0) {
                    break;
                }

                local.pushPose();
                local.translate(0, -i, 0);
                boolean isBottomEnd = i == barLength - 1;
                renderEnergy(local.last(), buffer, facing, filledPixels, isBottomEnd);
                filledPixels -= isBottomEnd ? 13 : 16;
                local.popPose();
            }
        }));
    }

    private static void extractIO(CapacitorBankBlockEntity capacitorBank, Level level, List<DrawOp> ops, Direction facing) {
        int light = LightCoordsUtil.getLightCoords(level, capacitorBank.getBlockPos().relative(facing));

        CapacitorBankManager.CapacitorSyncData data = CapacitorBankManager.getData(capacitorBank.getUuid());
        if (data == null) {
            return;
        }

        Size size = findSize(capacitorBank, facing);
        Identifier texture = size.getTexture();
        ops.add((poseStack, collector) -> collector.submitCustomGeometry(poseStack, EIORenderTypes.blockCutout(),
                (pose, buffer) -> renderTexture(pose, buffer, facing, texture, light)));

        if ((-size.x0 == size.x1 || -size.x0 +1 == size.x1)
            && (-size.y0 == size.y1 || -size.y0 +1 == size.y1)) {
            int height = size.y1 - size.y0 + 1;
            int width = size.x1 - size.x0 + 1;
            boolean isLongInformation = height > 1.4f * width;
            long added = data.added();
            long send = data.send();

            ops.add((poseStack, collector) -> {
                poseStack.pushPose();
                poseStack.translate(0.5, 0.5, 0.5);
                poseStack.rotate(Axis.YN.rotationDegrees(facing.get2DDataValue()*90));
                poseStack.translate(width%2 == 0 ? 0.5f : 0, height%2 == 0 ? -0.5f : 0,0.502f);
                poseStack.scale(1/16f,-1/16f,1/16f);
                Font font = Minecraft.getInstance().font;
                float fontWidthScale = width / (float)font.width("OutputOutput");
                float fontHeightScale = height / (float)(font.lineHeight * 5);
                float scale = Math.min(fontWidthScale, fontHeightScale) * 16;
                poseStack.scale(scale,scale,scale);
                if (!isLongInformation) {
                    drawCentered(poseStack, collector, font, "I/0", -font.lineHeight * 1.5f, 0xFF000000, light);
                    long energySurplus = added - send;
                    int color = 0xFF000000;
                    if (energySurplus > 0) {
                        color = 0xFF00FF00;
                    }

                    if (energySurplus < 0) {
                        color = 0xFFFF0000;
                    }

                    drawCentered(poseStack, collector, font, String.valueOf(energySurplus), font.lineHeight * 0.5f, color, light);
                } else {
                    drawCentered(poseStack, collector, font, "Input", -font.lineHeight * 3.5f, 0xFF000000, light);
                    drawCentered(poseStack, collector, font, String.valueOf(added), -font.lineHeight * 1.5f, 0xFF00FF00, light);
                    drawCentered(poseStack, collector, font, "Output", font.lineHeight * 0.5f, 0xFF000000, light);
                    drawCentered(poseStack, collector, font, String.valueOf(send), font.lineHeight * 2.5f, 0xFFFF0000, light);
                }
                poseStack.popPose();
            });
        }
    }

    private static void drawCentered(PoseStack poseStack, SubmitNodeCollector collector, Font font, String text, float y,
            int color, int light) {
        collector.submitText(poseStack, -font.width(text) / 2f, y, Component.literal(text).getVisualOrderText(), false,
                Font.DisplayMode.NORMAL, light, color, 0, 0);
    }

    /**
     * relative is bottom-right positive
     */
    private static DisplayMode getDisplayModeRelative(CapacitorBankBlockEntity blockEntity, Direction horizontalFacing, Vector2i relative) {
        if (blockEntity.getLevel() == null) {
            return DisplayMode.NONE;
        }

        return getDisplayModeRelative(blockEntity.getLevel(), horizontalFacing, blockEntity.getBlockPos(), relative);
    }

    private static DisplayMode getDisplayModeRelative(Level level, Direction horizontalFacing, BlockPos pos, Vector2i relative) {
        pos = pos.below(relative.y());
        pos = pos.relative(horizontalFacing.getClockWise(), -relative.x);
        if (level.getBlockEntity(pos) instanceof CapacitorBankBlockEntity capacitorBank) {
            return capacitorBank.getDisplayMode(horizontalFacing);
        }
        return DisplayMode.NONE;
    }


    public static void renderBottomHalf(PoseStack.Pose pose, VertexConsumer consumer, Direction facing, boolean isEnd) {
        TextureAtlasSprite texture = ClientSprites.block(isEnd ? END_BAR : FULL_BAR);
        float inset = -0.001F;
        RenderUtil.renderFace(facing, pose, consumer, texture, 0, 0, inset, 1, 0.5f, 0xFFFFFFFF);
    }

    public static void renderTopHalf(PoseStack.Pose pose, VertexConsumer consumer, Direction facing, boolean isEnd) {
        TextureAtlasSprite texture = ClientSprites.block(isEnd ? END_BAR : FULL_BAR);
        float inset = -0.001F;
        RenderUtil.renderFace(facing, pose, consumer, texture, 0, 0.5f, inset, 1, 0.5f, 0xFFFFFFFF);
    }

    public static void renderEnergy(PoseStack.Pose pose, VertexConsumer consumer, Direction facing, int pixels, boolean isBottomEnd) {
        TextureAtlasSprite texture = ClientSprites.block(ENERGY_BAR);
        float inset = -0.002F;
        RenderUtil.renderFace(facing, pose, consumer, texture, 0, isBottomEnd ? 3/16f : 0, inset, 1, Math.min(pixels, isBottomEnd ? 13 : 16)/16f, 0xFFFFFFFF);
    }

    public static void renderTexture(PoseStack.Pose pose, VertexConsumer consumer, Direction facing, Identifier rl, int light) {
        TextureAtlasSprite texture = ClientSprites.block(rl);
        float inset = -0.001F;
        RenderUtil.renderFace(facing, pose, consumer, texture, 0, 0, inset, 1, 1, 0xFFFFFFFF, light);
    }

    @Override
    public int getViewDistance() {
        return 92;
    }

    @Override
    public AABB getRenderBoundingBox(CapacitorBankBlockEntity blockEntity) {
        var pos = blockEntity.getBlockPos();
        return AABB.ofSize(new Vec3(pos.getX(), pos.getY(), pos.getZ()), 32, 32, 32);
    }

    //TODO test performance, potentially try to cache
    private static Size findSize(CapacitorBankBlockEntity capacitorBank, Direction facing) {
        int x0 = 0;
        int y0 = 0;
        int x1 = 0;
        int y1 = 0;
        //expand right
        for (int i = 1; i < 16; i++) {
            if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(i, 0)) != DisplayMode.IO) {
                break;
            }

            x1 = i;
        }
        //expand left
        for (int i = 1; i < 16 - x1; i++) {
            if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(-i, 0)) != DisplayMode.IO) {
                break;
            }

            x0 = -i;
        }
        //expand down
        downSearch:
        for (int i = 1; i < 16; i++) {
            int checked = 0;
            for (int x = x0; x <= x1; x++) {
                if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(x, i)) == DisplayMode.IO) {
                    checked++;
                } else {
                    if (checked > 0) {
                        return new Size(0,0,0,0);
                    }

                    break downSearch;
                }
            }
            y1 = i;

        }
        //expand up
        upSearch:
        for (int i = 1; i < 16 -y1; i++) {
            int checked = 0;
            for (int x = x0; x <= x1; x++) {
                if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(x, -i)) == DisplayMode.IO) {
                    checked++;
                } else {
                    if (checked > 0) {
                        return new Size(0,0,0,0);
                    }

                    break upSearch;
                }
            }
            y0 = -i;

        }

        return validateSize(new Size(x0, y0, x1, y1), capacitorBank, facing);
    }

    private static Size validateSize(Size size, CapacitorBankBlockEntity capacitorBank, Direction facing) {
        for (int x = size.x0; x <= size.x1; x++) {
            if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(x, size.y0-1)) == DisplayMode.IO) {
                return new Size(0,0, 0, 0);
            }

            if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(x, size.y1+1)) == DisplayMode.IO) {
                return new Size(0,0, 0, 0);
            }
        }

        for (int y = size.y0; y <= size.y1; y++) {
            if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(size.x0-1, y)) == DisplayMode.IO) {
                return new Size(0,0, 0, 0);
            }

            if (getDisplayModeRelative(capacitorBank, facing, new Vector2i(size.x1+1, y)) == DisplayMode.IO) {
                return new Size(0,0, 0, 0);
            }
        }

        return size;
    }

    private record Size(int x0, int y0, int x1, int y1) {
        Identifier getTexture() {
            boolean isLeft = x0 == 0;
            boolean isRight = x1 == 0;
            boolean isSmallX = isLeft && isRight;
            boolean isUp = y0 == 0;
            boolean isDown = y1 == 0;
            boolean isSmallY = isUp && isDown;

            if (isSmallX && isSmallY) {
                return IO_1X1;
            }

            if (isSmallY) {
                if (isLeft) {
                    return EnderIO.rl("block/capacitor_additionals/small_r");
                }

                if (isRight) {
                    return EnderIO.rl("block/capacitor_additionals/small_l");
                }

                return EnderIO.rl("block/capacitor_additionals/small_lr");
            }

            if (isSmallX) {
                if (isUp) {
                    return EnderIO.rl("block/capacitor_additionals/small_u");
                }

                if (isDown) {
                    return EnderIO.rl("block/capacitor_additionals/small_d");
                }

                return EnderIO.rl("block/capacitor_additionals/small_ud");
            }

            if (isUp) {
                if (isLeft) {
                    return EnderIO.rl("block/capacitor_additionals/corner_tr");
                }

                if (isRight) {
                    return EnderIO.rl("block/capacitor_additionals/corner_tl");
                }
                
                return EnderIO.rl("block/capacitor_additionals/side_t");
            }

            if (isDown) {
                if (isLeft) {
                    return EnderIO.rl("block/capacitor_additionals/corner_br");
                }

                if (isRight) {
                    return EnderIO.rl("block/capacitor_additionals/corner_bl");
                }

                return EnderIO.rl("block/capacitor_additionals/side_b");
            }

            if (isLeft) {
                return EnderIO.rl("block/capacitor_additionals/side_r");
            }

            if (isRight) {
                return EnderIO.rl("block/capacitor_additionals/side_l");
            }

            return IO_FULL;
        }
    }
}
