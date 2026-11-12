package com.enderio.enderio.client.content.machines.gui.screen;

import com.enderio.core.platform.client.ClientServices;
import com.enderio.enderio.client.foundation.renderer.BlockSceneRenderState;
import com.enderio.enderio.config.machines.MachinesConfig;
import com.enderio.enderio.content.enderface.EnderfaceBlockEntity;
import com.enderio.enderio.foundation.network.packets.ServerboundEnderfaceInteractPacket;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shows the blocks around an enderface. Since 26.x the blocks are drawn through a GUI picture-in-picture
 * ({@link BlockSceneRenderState}); block models and fluids are extracted once and rebuilt on
 * {@link #setWorldNeedsRebuild()}, block entities every frame (so their animations run).
 */
public class EnderfaceScreen extends Screen {
    private static final Quaternionf ROT_180_Z = Axis.ZP.rotation((float) Math.PI);
    private static final boolean DEBUG_SELECTION_POSITION = false;
    private static final Vec3 RAY_ORIGIN = new Vec3(1.5, 1.5, 1.5);
    private static final Vec3 RAY_START = new Vec3(1.5, 1.5, -1);
    private static final Vec3 RAY_END = new Vec3(1.5, 1.5, 3);
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private final BlockPos enderfacePos;
    private final ClientLevel world;

    private float pitch = -45;
    private float yaw = 45;

    private boolean chunkLoaded;

    private int gw;
    private int gh;
    private int guiLeft;
    private int guiTop;
    private int finalGw;
    private int finalGh;
    // private boolean animateInX = true;
    private boolean animateInX = false;
    private boolean animateInY = false;

    private final Vector3f origin = new Vector3f();

    private final int range;

    private float distance;

    private long initTime;

    private BlockPos selectedPos;
    private Direction selectedSide;
    private Vec3 selectedLocation;

    private Vec3 eyePosition;

    private boolean worldNeedsRebuild = true;
    private List<BlockSceneRenderState.Element> worldElements = List.of();
    private List<BlockPos> blockEntityPositions = List.of();

    public EnderfaceScreen(BlockPos pos, ClientLevel world) {
        super(Component.literal("Ender IO"));
        this.enderfacePos = pos;
        this.world = world;

        range = MachinesConfig.COMMON.ENDERFACE_RANGE.getAsInt();
        distance = 20;

        BlockEntity blockEntity = world.getBlockEntity(enderfacePos);

        if (blockEntity instanceof EnderfaceBlockEntity enderface) {
            pitch = enderface.getLastUiPitch();
            yaw = enderface.getLastUiYaw();
            distance = enderface.getLastUiDistance();
        }

        origin.set(enderfacePos.getX() + 0.5, enderfacePos.getY() + 0.5, enderfacePos.getZ() + 0.5);

        chunkLoaded = world.isLoaded(enderfacePos);
    }

    @Override
    public void onClose() {
        super.onClose();
        BlockEntity te = world.getBlockEntity(enderfacePos);
        if (te instanceof EnderfaceBlockEntity enderface) {
            enderface.setLastUiPitch(pitch);
            enderface.setLastUiYaw(yaw);
            enderface.setLastUiDistance(distance);
        }
    }

    /**
     * Adds the buttons (and other controls) to the screen in question.
     */
    @Override
    public void init() {
        finalGw = width * 1;
        finalGh = height * 1;
        // gw = finalGw - 1;
        // gh = finalGh - 1;
        gw = finalGw;
        gh = finalGh;
        // gw = 0;
        // gh = 0;
        guiLeft = (width - gw) / 2;
        guiTop = (height - gh) / 2;

        initTime = world.getGameTime();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();

        double dx = dragX / (double) Minecraft.getInstance().getWindow().getGuiScaledWidth();
        double dy = dragY / (double) Minecraft.getInstance().getWindow().getGuiScaledHeight();

        if (Minecraft.getInstance().hasControlDown() || Minecraft.getInstance().hasShiftDown()) {
            distance -= dy * 15;
        } else {
            yaw -= dx * 180;
            pitch += dy * 180;
            pitch = (float) Mth.clamp(pitch, -80, 80);
        }

        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        distance += deltaY;
        distance = Math.min(40, Math.max(10, distance)); // clamp
        return true;
    }

    private Iterable<BlockPos> getShownPositions() {
        return BlockPos.betweenClosed(enderfacePos.offset(-range, -range, -range),
                enderfacePos.offset(range, range, range));
    }

    private Quaternionf getGuiWorldTransform() {
        Quaternionf rotPitch = Axis.XN.rotationDegrees(pitch);
        Quaternionf rotYaw = Axis.YP.rotationDegrees(yaw);

        // Build block transformation matrix
        // Rotate 180 around Z, otherwise the block is upside down
        Quaternionf blockTransform = new Quaternionf(ROT_180_Z);
        // Rotate around X (pitch) in negative direction
        blockTransform.mul(rotPitch);
        // Rotate around Y (yaw)
        blockTransform.mul(rotYaw);

        return blockTransform;
    }

    public void setWorldNeedsRebuild() {
        this.worldNeedsRebuild = true;
    }

    private void renderWorld(GuiGraphicsExtractor graphics, float partialTick) {
        if (worldNeedsRebuild) {
            List<BlockSceneRenderState.Element> elements = new ArrayList<>();
            List<BlockPos> blockEntities = new ArrayList<>();
            getShownPositions().forEach(pos -> {
                BlockSceneRenderState.extractBlock(elements, world, pos.immutable(), relative(pos), 255, partialTick,
                        false);
                if (world.getBlockEntity(pos) != null) {
                    blockEntities.add(pos.immutable());
                }
            });
            worldElements = elements;
            blockEntityPositions = blockEntities;
            worldNeedsRebuild = false;
        }

        List<BlockSceneRenderState.Element> frame = new ArrayList<>(worldElements);
        for (BlockPos pos : blockEntityPositions) {
            BlockSceneRenderState.extractBlockEntityAt(frame, world, pos, relative(pos), partialTick);
        }

        ClientServices.CLIENT.submitPictureInPicture(graphics, new BlockSceneRenderState(frame,
                getGuiWorldTransform(), 0, 0, width, height, distance, ClientServices.CLIENT.currentScissor(graphics)));
    }

    private Vector3f relative(BlockPos pos) {
        return new Vector3f(pos.getX() - origin.x, pos.getY() - origin.y, pos.getZ() - origin.z);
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
    private BlockHitResult raycast(BlockPos pos, float diffX, float diffY, Matrix4f transform) {
        var state = world.getBlockState(pos);
        // Get block's shape and cast a ray through it
        VoxelShape shape = state.getShape(world, pos);
        if (shape == Shapes.empty()) {
            return null;
        }

        // Add mouse offset to start and end vectors
        Vec3 start = RAY_START.add(diffX, diffY, 0);
        Vec3 end = RAY_END.add(diffX, diffY, 0);

        // Rotate start and end vectors around the block
        start = transform(start, transform);
        end = transform(end, transform);

        Vector3f centerPos = new Vector3f(pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f).sub(origin);
        shape = shape.move(centerPos.x(), centerPos.y(), centerPos.z());
        return shape.clip(start, end, POS);
    }

    private record HitCandidate(BlockHitResult hitResult, BlockPos realHitPos, Vec3 locationOffset) {
    }

    private void updateCamera(int mouseX, int mouseY) {
        Quaternionf rotPitch = Axis.XN.rotationDegrees(pitch);
        Quaternionf rotYaw = Axis.YP.rotationDegrees(yaw);

        // Build ray transformation matrix
        // Rotate 180 around Z, otherwise the block is upside down
        Matrix4f rayTransform = new Matrix4f();
        rayTransform.set(ROT_180_Z);
        // Rotate around Y (yaw)
        rayTransform.rotate(rotYaw);
        // Rotate around X (pitch) in negative direction
        rayTransform.rotate(rotPitch);

        // Calculate mouse offset from center and scale to the block space
        int centerX = width / 2, centerY = height / 2;

        float diffX = (mouseX - centerX) / distance;
        float diffY = (mouseY - centerY) / distance;

        List<HitCandidate> candidates = new ArrayList<>();

        getShownPositions().forEach(pos -> {
            var hitResult = raycast(pos, diffX, diffY, rayTransform);

            if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
                candidates.add(new HitCandidate(hitResult, pos.immutable(),
                        hitResult.getLocation().subtract(POS.getX(), POS.getY(), POS.getZ())));
            }
        });

        eyePosition = transform(RAY_START, rayTransform).add(origin.x, origin.y, origin.z);

        var candidate = candidates.stream()
                .min(Comparator.comparingDouble(entry -> entry.realHitPos().distToCenterSqr(eyePosition)))
                .orElse(null);

        if (candidate != null) {
            selectedPos = candidate.realHitPos();
            selectedSide = candidate.hitResult.getDirection();
            selectedLocation = candidate.locationOffset();
        } else {
            selectedLocation = null;
            selectedPos = null;
            selectedSide = null;
        }
    }

    /**
     * Draws the screen and all the components in it.
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int par1, int par2, float partialTick) {
        // The background (blur) is extracted by Screen#extractRenderStateWithTooltipAndSubtitles already; extracting it
        // again here crashed ("Can only blur once per frame").
        drawEnderfaceBackground(graphics);

        if (!animateInX && !animateInY) {

            if (chunkLoaded) {
                updateCamera(par1, par2);
                renderWorld(graphics, partialTick);
            } else {
                graphics.centeredText(Minecraft.getInstance().font, "EnderIO chunk not loaded.", width / 2,
                        height / 2 - 32, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == InputConstants.MOUSE_BUTTON_RIGHT && selectedPos != null) {
            if (DEBUG_SELECTION_POSITION) {
                System.out.println(selectedPos);
                System.out.println(selectedSide);
                System.out.println(selectedLocation);
                System.out.println(world.getBlockState(selectedPos));
            }
            // Open menu here
            ClientPacketDistributor.sendToServer(new ServerboundEnderfaceInteractPacket(
                    new BlockHitResult(selectedLocation, selectedSide, selectedPos, false)));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private float portalFade = 1;

    private void drawEnderfaceBackground(GuiGraphicsExtractor graphics) {

        int w = gw;
        int h = gh;
        int left = guiLeft;
        int top = guiTop;
        int cx = left + w / 2;
        int cy = top + h / 2;

        // black outline
        graphics.fill(left, top, left + w, top + h, 0xFF000000);
        left += 1;
        top += 1;
        w -= 2;
        h -= 2;

        // border
        int topH = 0xFFFFFFFF;
        int botH = 0xFF555555;
        int rightH = 0xFF555555;
        int leftH = 0xFFFFFFFF;
        if (animateInX) {
            leftH = 0xFF555555;
            rightH = 0xFFFFFFFF;
        }
        if (animateInY) {
            topH = 0xFF555555;
            botH = 0xFFFFFFFF;
        }

        left += 1;
        top += 1;
        w -= 2;
        h -= 2;
        graphics.fill(left, top, left + w, top + h, 0xFF00331C);
    }
}
