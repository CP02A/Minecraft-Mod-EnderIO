package com.enderio.enderio.client.content.tools;

import com.enderio.core.platform.client.RenderStateData;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.integration.ClientIntegration;
import com.enderio.enderio.api.integration.Integration;
import com.enderio.enderio.api.integration.IntegrationManager;
import com.enderio.enderio.content.tools.hang_glider.PlayerMovementHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders active hang gliders on players and poses gliding players.
 * <p>
 * Player data is captured into the render state by {@link #extract(Player, AvatarRenderState)} (registered as an
 * avatar render state modifier); the layer and {@link #setupRotations} only read the render state.
 */
public class ActiveGliderRenderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public static final RenderStateData<GliderRenderData> GLIDER_DATA =
            ClientServices.CLIENT.renderStateData(EnderIO.rl("hang_glider"));

    public record GliderRenderData(List<ClientIntegration.HangGliderSubmitter> gliders, boolean gliding,
            float headYawOffset) {
    }

    public ActiveGliderRenderLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    /**
     * Capture glider rendering data for the player. Also neutralises walking and attack animations while gliding.
     */
    public static void extract(Player player, AvatarRenderState state) {
        List<ClientIntegration> clientIntegrations = getActiveGliders(player);
        if (clientIntegrations.isEmpty()) {
            GLIDER_DATA.set(state, null);
            return;
        }

        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        List<ClientIntegration.HangGliderSubmitter> gliders = new ArrayList<>();
        for (ClientIntegration integration : clientIntegrations) {
            var submitter = integration.extractHangGlider(player, partialTick);
            if (submitter != null) {
                gliders.add(submitter);
            }
        }

        boolean gliding = PlayerMovementHandler.isGliding(player);
        GLIDER_DATA.set(state, new GliderRenderData(gliders, gliding,
                Mth.clamp(player.yHeadRot - player.yBodyRot, -360, 360)));

        if (gliding) {
            state.swingAnimation = 0;
            state.walkAnimationPos = 0;
            state.walkAnimationSpeed = 0;
            state.capeFlap = 0;
            state.capeLean = 0;
            state.capeLean2 = 0;
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords,
            AvatarRenderState state, float yRot, float xRot) {
        GliderRenderData data = GLIDER_DATA.get(state);
        if (data == null || data.gliders().isEmpty()) {
            return;
        }

        poseStack.pushPose();
        poseStack.rotate(Axis.ZP.rotationDegrees(180));
        poseStack.translate(0, 0.5, -0.2);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        for (var glider : data.gliders()) {
            glider.submit(poseStack, submitNodeCollector, lightCoords, overlay);
        }
        poseStack.popPose();
    }

    private static List<ClientIntegration> getActiveGliders(Player player) {
        return IntegrationManager.getIf(integration -> integration.getGliderMovementInfo(player).isPresent(),
                Integration::getClientIntegration);
    }

    /**
     * Called from {@code GliderRotationMixin} after the vanilla body rotations were applied.
     */
    public static void setupRotations(LivingEntityRenderState state, PoseStack poseStack) {
        @Nullable
        GliderRenderData data = GLIDER_DATA.get(state);
        if (data == null || data.gliders().isEmpty() || !data.gliding()) {
            return;
        }

        poseStack.rotate(Axis.ZN.rotationDegrees(data.headYawOffset()));
        poseStack.rotate(Axis.XP.rotationDegrees(-100));
    }
}
