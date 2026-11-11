package com.enderio.enderio.foundation.integrations;

import com.enderio.enderio.api.integration.ClientIntegration;
import com.enderio.enderio.client.content.tools.GliderModels;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class EnderIOSelfClientIntegration implements ClientIntegration {

    public static final ClientIntegration INSTANCE = new EnderIOSelfClientIntegration();

    private static final int[] NO_TINTS = new int[0];

    @Override
    @Nullable
    public HangGliderSubmitter extractHangGlider(Player player, float partialTick) {
        Optional<Item> activeGliderItem = EnderIOSelfIntegration.INSTANCE.getActiveGliderItem(player);
        if (activeGliderItem.isEmpty()) {
            return null;
        }

        QuadCollection model = GliderModels.get(activeGliderItem.get());
        if (model == null) {
            return null;
        }

        ItemQuads quads = ItemQuads.split(model.getAll());
        boolean crouching = player.isShiftKeyDown();
        return (poseStack, collector, light, overlay) -> {
            poseStack.pushPose();
            poseStack.scale(1.5f, 1.5f, 1.5f);
            poseStack.translate(0, -0.6f, 0.7f);

            if (crouching) {
                poseStack.translate(0, 0.05, 0);
            }

            // The glider models are authored like item models centred on the origin.
            poseStack.translate(-0.5f, -0.5f, -0.5f);
            collector.submitItem(poseStack, ItemDisplayContext.NONE, light, overlay, 0, NO_TINTS, quads,
                    ItemStackRenderState.FoilType.NONE);
            poseStack.popPose();
        };
    }
}
