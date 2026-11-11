package com.enderio.enderio.client.content.travel;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.travel.RegisterTravelRenderersEvent;
import com.enderio.enderio.api.travel.TravelRenderer;
import com.enderio.enderio.api.travel.TravelTarget;
import com.enderio.enderio.api.travel.TravelTargetApi;
import com.enderio.enderio.api.travel.TravelTargetType;
import com.enderio.enderio.client.content.keymaps.KeymapHandler;
import com.enderio.enderio.content.travel.TravelHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(value = Dist.CLIENT)
public class TravelTargetRendering {

    private static final ContextKey<List<Extracted>> EXTRACTED_TARGETS = new ContextKey<>(EnderIO.rl("travel_targets"));

    private record Extracted(BlockPos pos, TravelRenderer.Submitter submitter) {
    }

    private static Map<TravelTargetType<?>, TravelRenderer<?>> RENDERERS;

    public static void init() {
        var event = new RegisterTravelRenderersEvent();
        ModLoader.postEvent(event);
        var factories = event.getRenderers();

        RENDERERS = new HashMap<>();
        factories.forEach((t, f) -> RENDERERS.put(t, f.createRenderer()));
    }

    @Nullable
    public static <T extends TravelTarget> TravelRenderer<T> getRenderer(TravelTargetType<T> type) {
        // noinspection unchecked
        return (TravelRenderer<T>) RENDERERS.get(type);
    }

    @Nullable
    private static <T extends TravelTarget> TravelRenderer.Submitter extract(T target, ClientLevel level, Camera camera,
            double distanceSquared, boolean isActive, float partialTick) {
        // noinspection unchecked
        TravelRenderer<T> renderer = getRenderer((TravelTargetType<T>) target.type());
        if (renderer == null) {
            return null;
        }

        return renderer.extract(target, level, camera, distanceSquared, isActive, partialTick);
    }

    @SubscribeEvent
    public static void extractLevel(ExtractLevelRenderStateEvent event) {
        ClientLevel level = event.getLevel();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || RENDERERS == null) {
            return;
        }

        if (!TravelHandler.canTeleport(player) && !KeymapHandler.showTravelTargets()) {
            return;
        }

        boolean itemTeleport = TravelHandler.canItemTeleport(player) || KeymapHandler.showTravelTargets();

        // needed for smooth rendering
        // the boolean value controls whether it's still smooth while the game world is
        // paused (e.g. /tick freeze)
        float partialTick = event.getDeltaTracker().getGameTimeDeltaPartialTick(true);

        List<Extracted> extracted = new ArrayList<>();
        @Nullable
        TravelTarget activeTarget = TravelHandler.getTeleportAnchorTarget(player).orElse(null);
        for (TravelTarget target : TravelTargetApi.INSTANCE.getAll(level)) {
            double range = itemTeleport ? target.item2BlockRange() : target.block2BlockRange();
            double distanceSquared = target.pos().distToCenterSqr(player.position());
            if (range * range < distanceSquared || distanceSquared < TravelHandler.MIN_TELEPORTATION_DISTANCE_SQUARED
                    || TravelHandler.isTeleportPositionClear(level, target.pos()).isEmpty()) {
                continue;
            }

            boolean active = activeTarget == target;
            var submitter = extract(target, level, event.getCamera(), distanceSquared, active, partialTick);
            if (submitter != null) {
                extracted.add(new Extracted(target.pos(), submitter));
            }
        }

        event.getRenderState().setRenderData(EXTRACTED_TARGETS, extracted.isEmpty() ? null : extracted);
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        List<Extracted> extracted = event.getLevelRenderState().getRenderData(EXTRACTED_TARGETS);
        if (extracted == null) {
            return;
        }

        CameraRenderState camera = event.getLevelRenderState().cameraRenderState;
        Vec3 cameraPos = camera.pos;
        PoseStack poseStack = event.getPoseStack();
        for (Extracted target : extracted) {
            poseStack.pushPose();
            poseStack.translate(target.pos().getX() - cameraPos.x, target.pos().getY() - cameraPos.y,
                    target.pos().getZ() - cameraPos.z);
            target.submitter().submit(poseStack, event.getSubmitNodeCollector(), camera);
            poseStack.popPose();
        }
    }
}
