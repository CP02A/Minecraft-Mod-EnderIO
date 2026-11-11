package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.PlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Player tick callbacks for {@code PlatformEvents#onPlayerTick} (Fabric API has no player tick event). Same points
 * as NeoForge's {@code PlayerTickEvent.Pre/Post}: start and end of {@link Player#tick()}, on both logical sides.
 */
@Mixin(Player.class)
abstract class PlayerTickMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void endercore$tickStart(CallbackInfo ci) {
        FabricPlatformEvents.firePlayerTick(PlatformEvents.TickPhase.START, (Player) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void endercore$tickEnd(CallbackInfo ci) {
        FabricPlatformEvents.firePlayerTick(PlatformEvents.TickPhase.END, (Player) (Object) this);
    }
}
