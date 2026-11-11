package com.enderio.enderio.api.travel;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.jetbrains.annotations.Nullable;

/**
 * Renders a travel target in the world while the player can teleport.
 * <p>
 * Rendering is split like vanilla's render state system: {@link #extract} runs on the main thread with level access
 * and captures everything needed; the returned {@link Submitter} must only use the captured values.
 */
public interface TravelRenderer<T extends TravelTarget> {
    /**
     * @return the submitter drawing this target, or {@code null} to draw nothing.
     */
    @Nullable
    Submitter extract(T travelData, ClientLevel level, Camera camera, double distanceSquared, boolean active,
            float partialTick);

    @FunctionalInterface
    interface Submitter {
        /**
         * @param poseStack pose relative to the block being rendered
         */
        void submit(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera);
    }
}
