package com.enderio.enderio.mixin;

import com.enderio.enderio.client.content.tools.ActiveGliderRenderLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class GliderRotationMixin {

    @Inject(method = "setupRotations", at = @At(value = "RETURN"))
    private void enderio$applyGliderRotation(LivingEntityRenderState state, PoseStack poseStack, float bodyRot,
            float entityScale, CallbackInfo ci) {
        ActiveGliderRenderLayer.setupRotations(state, poseStack);
    }
}
