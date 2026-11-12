package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.platform.fabric.client.FabricClientHooks;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code PlatformClient#registerAvatarRenderStateModifier}: after vanilla extracted an avatar's (player or mannequin)
 * render state, as NeoForge's render state modifiers. Client only.
 */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
        at = @At("TAIL"))
    private void endercore$modifyRenderState(Avatar avatar, AvatarRenderState renderState, float partialTicks,
        CallbackInfo ci) {
        FabricClientHooks.onExtractAvatarRenderState(avatar, renderState);
    }
}
