package com.enderio.enderio.api.integration;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true, since = "8.0.5")
public interface ClientIntegration {

    ClientIntegration NOOP = new ClientIntegration() {};

    /**
     * Prepare rendering of your hang glider. Only called if {@linkplain Integration#getGliderMovementInfo(Player)}
     * returns a non empty optional.
     * <p>
     * Called on the main thread while the player's render state is extracted: read everything you need from the
     * player here, and return a submitter that only uses the captured values.
     *
     * @return the submitter, or {@code null} if there is nothing to render.
     */
    @Nullable
    default HangGliderSubmitter extractHangGlider(Player player, float partialTick) {
        return null;
    }

    @FunctionalInterface
    interface HangGliderSubmitter {
        /**
         * @param poseStack pose relative to the player's body, already rotated for gliding.
         */
        void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay);
    }
}
