package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.platform.fabric.client.FabricClientHooks;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code PlatformClient#onMovementInputUpdate}: right after {@code input.tick()} in {@code aiStep}, where NeoForge
 * fires {@code MovementInputUpdateEvent}. Client only.
 */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Shadow
    public ClientInput input;

    @Inject(method = "aiStep", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/player/ClientInput;tick()V"))
    private void endercore$onMovementInputUpdate(CallbackInfo ci) {
        FabricClientHooks.onMovementInputUpdate((LocalPlayer) (Object) this, input);
    }
}
