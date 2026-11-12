package com.enderio.enderio.client.content.travel;

import com.enderio.core.platform.client.ClientServices;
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
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TravelTargetRendering {

    private record Extracted(BlockPos pos, TravelRenderer.Submitter submitter) {
    }

    private static Map<TravelTargetType<?>, TravelRenderer<?>> RENDERERS;

    public static void register() {
        ClientServices.CLIENT.registerLevelRenderer(EnderIO.rl("travel_targets"), TravelTargetRendering::extractLevel,
                TravelTargetRendering::submit);
    }

    public static void init() {
        var event = RegisterTravelRenderersEvent.LISTENERS.post(new RegisterTravelRenderersEvent());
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

    /**
     * @return the targets to draw, or null for none.
     */
    @Nullable
    private static List<Extracted> extractLevel(ClientLevel level, Camera camera, DeltaTracker deltaTracker) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || RENDERERS == null) {
            return null;
        }

        if (!TravelHandler.canTeleport(player) && !KeymapHandler.showTravelTargets()) {
            return null;
        }

        boolean itemTeleport = TravelHandler.canItemTeleport(player) || KeymapHandler.showTravelTargets();

        // needed for smooth rendering
        // the boolean value controls whether it's still smooth while the game world is
        // paused (e.g. /tick freeze)
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);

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
            var submitter = extract(target, level, camera, distanceSquared, active, partialTick);
            if (submitter != null) {
                extracted.add(new Extracted(target.pos(), submitter));
            }
        }

        return extracted.isEmpty() ? null : extracted;
    }

    private static void submit(List<Extracted> extracted, PoseStack poseStack, SubmitNodeCollector collector,
            LevelRenderState levelRenderState) {
        CameraRenderState camera = levelRenderState.cameraRenderState;
        Vec3 cameraPos = camera.pos;
        for (Extracted target : extracted) {
            poseStack.pushPose();
            poseStack.translate(target.pos().getX() - cameraPos.x, target.pos().getY() - cameraPos.y,
                    target.pos().getZ() - cameraPos.z);
            target.submitter().submit(poseStack, collector, camera);
            poseStack.popPose();
        }
    }
}
