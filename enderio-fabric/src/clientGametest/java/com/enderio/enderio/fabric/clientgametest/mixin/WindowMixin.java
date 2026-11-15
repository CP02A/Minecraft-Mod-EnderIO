package com.enderio.enderio.fabric.clientgametest.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client game tests only (never in the released jar): the window never confines the cursor (SDL mouse grab), so the
 * mouse can always leave it while the tests run. Fabric's client game test API already cancels the relative-mode
 * grab and the cursor warps ({@code InputConstants.grabMouse/releaseMouse}) and all real keyboard/mouse events.
 */
@Mixin(Window.class)
public abstract class WindowMixin {
    @Inject(method = "updateWindowMouseGrab", at = @At("HEAD"), cancellable = true)
    private void enderio$neverGrabMouse(CallbackInfo ci) {
        ci.cancel();
    }
}
