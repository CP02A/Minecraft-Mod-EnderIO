package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.content.tools.vials.VoidVialItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge: {@code PlayerXpEvent.PickupXp} (void vial), fired when a server player can pick the orb up.
 */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"))
    private void enderio$onPickupXp(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer && player.takeXpDelay == 0) {
            VoidVialItem.collectEXP(player, (ExperienceOrb) (Object) this);
        }
    }
}
