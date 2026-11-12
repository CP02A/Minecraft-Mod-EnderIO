package com.enderio.enderio.client.foundation.widgets.ioconfig;

import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.client.gui.screen.BaseOverlay;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.io.IOConfigurable;
import com.enderio.enderio.client.foundation.ClientSprites;
import com.enderio.enderio.client.foundation.model.ModelRenderUtil;
import com.enderio.enderio.client.foundation.renderer.BlockSceneRenderState;
import com.enderio.enderio.client.foundation.renderer.EIORenderTypes;
import com.enderio.enderio.config.machines.MachinesConfig;
import com.enderio.enderio.foundation.block.entity.legacy.LegacyMachineBlockEntity;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import com.enderio.enderio.foundation.network.packets.ServerboundCycleIOConfigPacket;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Thanks XFactHD for help and providing a demo for a preview widget and raycast example
 * <a href="https://gist.github.com/XFactHD/4b214f98a1b30a590c6e0de6bd84602a">Preview Widget Gist</a>
 * <p>
 * Since 26.x the blocks are drawn through a GUI picture-in-picture ({@link BlockSceneRenderState}).
 */
public class IOConfigOverlay extends BaseOverlay {

    private static final Quaternionf ROT_180_Z = Axis.ZP.rotation((float) Math.PI);
    private static final Vec3 RAY_ORIGIN = new Vec3(1.5, 1.5, 1.5);
    private static final Vec3 RAY_START = new Vec3(1.5, 1.5, -1);
    private static final Vec3 RAY_END = new Vec3(1.5, 1.5, 3);
    private static final BlockPos POS = new BlockPos(1, 1, 1);
    private static final int Z_OFFSET = 100;
    private static final int OVERLAY_Z_OFFSET = 500;
    private static final Identifier IO_CONFIG_OVERLAY = EnderIO.rl("buttons/io_config_overlay");
    private static final Identifier SELECTED_ICON = EnderIO.rl("block/overlay/selected_face");
    private static final Minecraft MINECRAFT = Minecraft.getInstance();
    private final Vector3f worldOrigin;
    private final Vector3f multiblockSize;
    private final List<BlockPos> configurable = new ArrayList<>();
    private final List<BlockPos> neighbours = new ArrayList<>();
    private float scale = 20;
    private float pitch;
    private float yaw;
    private boolean neighbourVisible = true;
    private Optional<SelectedFace> selection = Optional.empty();

    // Neighbour Button
    public static final Identifier NEIGHBOURS_BTN = EnderIO.rl("buttons/neighbour");
    private final Rect2i neighBtnRect;

    public IOConfigOverlay(int x, int y, int width, int height, List<BlockPos> _configurable) {
        super(x, y, width, height, Component.empty());
        this.configurable.addAll(_configurable);

        if (configurable.size() == 1) {
            BlockPos bc = configurable.get(0);
            worldOrigin = new Vector3f(bc.getX() + 0.5f, bc.getY() + 0.5f, bc.getZ() + 0.5f);
            multiblockSize = new Vector3f(1, 1, 1);
        } else {
            Vector3f min = new Vector3f(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE);
            Vector3f max = new Vector3f(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE);
            for (BlockPos bc : configurable) {
                min.set(Math.min(bc.getX(), min.x()), Math.min(bc.getY(), min.y()), Math.min(bc.getZ(), min.z()));
                max.set(Math.max(bc.getX(), max.x()), Math.max(bc.getY(), max.y()), Math.max(bc.getZ(), max.z()));
            }
            multiblockSize = max;
            multiblockSize.sub(min);
            multiblockSize.mul(0.5f);
            worldOrigin = new Vector3f(min.x() + multiblockSize.x(), min.y() + multiblockSize.y(),
                    min.z() + multiblockSize.z());
            multiblockSize.mul(2);
        }

        var radius = Math.max(Math.max(multiblockSize.x(), multiblockSize.y()), multiblockSize.z());
        scale -= (radius - 1) * 3; // adjust later
        scale = Math.min(40, Math.max(10, scale)); // clamp

        configurable.forEach(pos -> {
            for (Direction dir : Direction.values()) {
                BlockPos loc = pos.relative(dir);
                if (!configurable.contains(loc) && !neighbours.contains(loc)) {
                    neighbours.add(loc);
                }
            }

        });
        pitch = MINECRAFT.player.getXRot();
        yaw = MINECRAFT.player.getYRot();

        neighBtnRect = new Rect2i(getX() + getWidth() - 2 - 16, getY() + getHeight() - 2 - 16, 16, 16);
    }

    @Override
    public int getAdditionalZOffset() {
        return OVERLAY_Z_OFFSET;
    }

    @Override
    public Object getValueForRestore() {
        return new RestoreData(this.visible, yaw, pitch, scale);
    }

    @Override
    public void restoreValue(Object value) {
        if (value instanceof RestoreData restoreData) {
            this.visible = restoreData.isVisible;
            this.yaw = restoreData.yaw;
            this.pitch = restoreData.pitch;
            this.scale = restoreData.scale;
        }
    }

    private record RestoreData(boolean isVisible, float yaw, float pitch, float scale) {
    }

    private static Vec3 transform(Vec3 vec, Matrix4f transform) {
        // Move vector to a (0,0,0) origin as the transformation matrix expects
        Vector4f vec4 = new Vector4f((float) (vec.x - RAY_ORIGIN.x), (float) (vec.y - RAY_ORIGIN.y),
                (float) (vec.z - RAY_ORIGIN.z), 1F);
        // Apply the transformation matrix
        vec4.mul(transform);
        // Move transformed vector back to the actual origin
        return new Vec3(vec4.x() + RAY_ORIGIN.x, vec4.y() + RAY_ORIGIN.y, vec4.z() + RAY_ORIGIN.z);
    }

    @Nullable
    private BlockHitResult raycast(BlockPos pos, BlockState state, float diffX, float diffY, Matrix4f transform) {
        // Add mouse offset to start and end vectors
        Vec3 start = RAY_START.add(diffX, diffY, 0);
        Vec3 end = RAY_END.add(diffX, diffY, 0);

        // Rotate start and end vectors around the block
        start = transform(start, transform);
        end = transform(end, transform);

        // Get block's shape and cast a ray through it
        VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        Vector3f centerPos = new Vector3f(pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f).sub(worldOrigin);
        shape = shape.move(centerPos.x(), centerPos.y(), centerPos.z());
        return shape.clip(start, end, POS);
    }

    public void toggleNeighbourVisibility() {
        neighbourVisible = !neighbourVisible;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.active && this.visible) {
            if (button == 0) {
                if (neighBtnRect.contains((int) mouseX, (int) mouseY)) {
                    toggleNeighbourVisibility();
                    this.playDownSound(MINECRAFT.getSoundManager());
                    return true;
                }
            }
            if (button == 1) {
                if (selection.isPresent()) {
                    var selectedFace = selection.get();
                    BlockEntity entity = MINECRAFT.level.getBlockEntity(selectedFace.blockPos);
                    if (entity instanceof LegacyMachineBlockEntity machine) {
                        machine.cycleIOMode(selectedFace.side);
                        this.playDownSound(MINECRAFT.getSoundManager());
                        return true;
                    } else if (entity instanceof IOConfigurable) {
                        ClientPacketDistributor.sendToServer(new ServerboundCycleIOConfigPacket(selectedFace.blockPos, selectedFace.side));
                        this.playDownSound(MINECRAFT.getSoundManager());
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (visible && isValidClickButton(event.buttonInfo()) && isMouseOver(mouseX, mouseY)
                && !neighBtnRect.contains((int) mouseX, (int) mouseY)) {
            double dx = dragX / (double) MINECRAFT.getWindow().getGuiScaledWidth();
            double dy = dragY / (double) MINECRAFT.getWindow().getGuiScaledHeight();
            yaw += 4 * (float) dx * 180;
            pitch += 2 * (float) dy * 180;

            pitch = Math.min(80, Math.max(-80, pitch)); // clamp

        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (visible) {
            scale -= deltaY;
            scale = Math.min(40, Math.max(10, scale)); // clamp
            return true;
        }
        return false;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (visible) {
            guiGraphics.enableScissor(getX(), getY(), getX() + width, getY() + height);
            guiGraphics.fill(getX(), getY(), getX() + width, getY() + height, 0xFF000000);

            // Calculate widget center
            int centerX = getX() + (width / 2);
            int centerY = getY() + (height / 2);
            // Calculate mouse offset from center and scale to the block space
            float diffX = (mouseX - centerX) / scale;
            float diffY = (mouseY - centerY) / scale;

            Quaternionf rotPitch = Axis.XN.rotationDegrees(pitch);
            Quaternionf rotYaw = Axis.YP.rotationDegrees(yaw);

            // Build block transformation matrix
            // Rotate 180 around Z, otherwise the block is upside down
            Quaternionf blockTransform = new Quaternionf(ROT_180_Z);
            // Rotate around X (pitch) in negative direction
            blockTransform.mul(rotPitch);
            // Rotate around Y (yaw)
            blockTransform.mul(rotYaw);


            // Build ray transformation matrix
            // Rotate 180 around Z, otherwise the block is upside down
            Matrix4f rayTransform = new Matrix4f();
            rayTransform.set(ROT_180_Z);
            // Rotate around Y (yaw)
            rayTransform.rotate(rotYaw);
            // Rotate around X (pitch) in negative direction
            rayTransform.rotate(rotPitch);

            // Ray-cast hit on block shape
            Map<BlockHitResult, BlockPos> hits = new HashMap<>();
            configurable.forEach(blockPos -> {
                BlockState state = MINECRAFT.level.getBlockState(blockPos);
                BlockHitResult hit = raycast(blockPos, state, diffX, diffY, rayTransform);
                if (hit != null && hit.getType() != HitResult.Type.MISS) {
                    hits.put(hit, blockPos);
                }

            });

            Vec3 eyePosition = transform(RAY_START, rayTransform).add(worldOrigin.x, worldOrigin.y, worldOrigin.z);
            selection = hits.entrySet()
                    .stream()
                    .min(Comparator.comparingDouble(entry -> entry.getValue().distToCenterSqr(eyePosition))) // find
                                                                                                             // closest
                                                                                                             // to eye
                    .map(closest -> new SelectedFace(closest.getValue(), closest.getKey().getDirection()));

            // Draw blocks and the selection
            renderWorld(guiGraphics, blockTransform, partialTick);
            renderOverlay(guiGraphics);

            guiGraphics.disableScissor();

            // after scissor to prevent clipping the tooltip
            renderNeighbourButton(guiGraphics, mouseX, mouseY);
        }
    }

    private void renderWorld(GuiGraphicsExtractor guiGraphics, Quaternionf transform, float partialTick) {
        List<BlockSceneRenderState.Element> elements = new ArrayList<>();
        var level = MINECRAFT.level;

        // Neighbours
        if (neighbourVisible) {
            int ghostAlpha = (int) (MachinesConfig.CLIENT.IO_CONFIG_NEIGHBOUR_TRANSPARENCY.get().floatValue() * 255);
            for (var neighbour : neighbours) {
                BlockSceneRenderState.extractBlock(elements, level, neighbour, relative(neighbour), ghostAlpha,
                        partialTick);
            }
        }

        // Configurable
        for (var configurable : configurable) {
            BlockSceneRenderState.extractBlock(elements, level, configurable, relative(configurable), 255, partialTick);
        }

        selection.ifPresent(selectedFace -> elements.add(selectionElement(selectedFace)));

        ClientServices.CLIENT.submitPictureInPicture(guiGraphics, new BlockSceneRenderState(elements,
                new Quaternionf(transform), getX(), getY(), getX() + width, getY() + height, scale,
                ClientServices.CLIENT.currentScissor(guiGraphics)));
    }

    private Vector3f relative(BlockPos pos) {
        return new Vector3f(pos.getX() - worldOrigin.x(), pos.getY() - worldOrigin.y(), pos.getZ() - worldOrigin.z());
    }

    private BlockSceneRenderState.Element selectionElement(SelectedFace selectedFace) {
        TextureAtlasSprite tex = ClientSprites.block(SELECTED_ICON);
        Vector3f offset = relative(selectedFace.blockPos);
        Vector3f[] vec = ModelRenderUtil.createQuadVerts(selectedFace.side, 0, 1, 1);
        Vector3f normal = selectedFace.side.getUnitVec3f().get(new Vector3f());
        return (poseStack, collector, camera) -> {
            poseStack.pushPose();
            poseStack.translate(offset.x(), offset.y(), offset.z());
            collector.submitCustomGeometry(poseStack, EIORenderTypes.blockTranslucent(), (pose, buffer) -> {
                float[][] uvs = { { tex.getU0(), tex.getV0() }, { tex.getU0(), tex.getV1() },
                        { tex.getU1(), tex.getV1() }, { tex.getU1(), tex.getV0() } };
                for (int i = 0; i < 4; i++) {
                    buffer.addVertex(pose, vec[i].x(), vec[i].y(), vec[i].z())
                            .setColor(0xFFFFFFFF)
                            .setUv(uvs[i][0], uvs[i][1])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(LightCoordsUtil.FULL_BRIGHT)
                            .setNormal(pose, normal.x(), normal.y(), normal.z());
                }
            });
            poseStack.popPose();
        };
    }

    private void renderOverlay(GuiGraphicsExtractor guiGraphics) {
        if (selection.isPresent()) {
            var selectedFace = selection.get();
            BlockEntity entity = MINECRAFT.level.getBlockEntity(selectedFace.blockPos);
            if (entity instanceof IOConfigurable ioConfigurable) {
                var ioMode = ioConfigurable.getIOMode(selectedFace.side);
                IOModeMap map = IOModeMap.getMapFromMode(ioMode);
                Rect2i iconBounds = map.getRect();
                guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, IO_CONFIG_OVERLAY, 48, 16, iconBounds.getX(), iconBounds.getY(), getX() + 4, getY() + height - 4 - MINECRAFT.font.lineHeight - iconBounds.getHeight(), iconBounds.getWidth(), iconBounds.getHeight());
                guiGraphics.text(MINECRAFT.font, map.getComponent(), getX() + 4,
                        getY() + height - 2 - MINECRAFT.font.lineHeight, 0xFFFFFFFF);
            }
        }
    }

    private void renderNeighbourButton(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, NEIGHBOURS_BTN, neighBtnRect.getX(), neighBtnRect.getY(), 16, 16);
        if (neighBtnRect.contains(mouseX, mouseY)) {
            guiGraphics.setTooltipForNextFrame(MINECRAFT.font, EIOCommonLang.TOGGLE_NEIGHBOUR.copy().withStyle(ChatFormatting.WHITE), mouseX, mouseY);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }

    private record SelectedFace(BlockPos blockPos, Direction side) {
    }
}
