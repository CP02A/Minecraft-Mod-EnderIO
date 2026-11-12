package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.platform.fabric.client.FabricClientHooks;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code PlatformClient#onMouseScroll}: the wheel moved while no screen is open, before the spectator menu, flying
 * speed or hotbar use it; cancelling skips them. Same point and deltas as NeoForge's
 * {@code InputEvent.MouseScrollingEvent} (Fabric's {@code ClientHotbarScrollEvents} only covers the hotbar branch).
 * Client only.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = "onScroll", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"))
    private void endercore$onMouseScroll(long handle, double xOffset, double yOffset, CallbackInfo ci,
        @Local(name = "scaledXOffset") double scaledXOffset, @Local(name = "scaledYOffset") double scaledYOffset) {
        if (FabricClientHooks.onMouseScroll(scaledXOffset, scaledYOffset)) {
            ci.cancel();
        }
    }
}
