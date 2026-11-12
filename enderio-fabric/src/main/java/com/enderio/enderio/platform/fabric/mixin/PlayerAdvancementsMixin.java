package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.content.tools.hang_glider.UseGliderAdvancementBenefit;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge: {@code AdvancementEvent.AdvancementEarnEvent} (hang glider benefit), fired when an advancement with a
 * display becomes done.
 */
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsMixin {
    @Shadow
    private ServerPlayer player;

    @Inject(method = "award", at = @At("HEAD"))
    private void enderio$rememberProgress(AdvancementHolder holder, String criterion,
        CallbackInfoReturnable<Boolean> cir, @Share("enderio$wasDone") LocalBooleanRef wasDone) {
        wasDone.set(((PlayerAdvancements) (Object) this).getOrStartProgress(holder).isDone());
    }

    @Inject(method = "award", at = @At("RETURN"))
    private void enderio$onAdvancementEarned(AdvancementHolder holder, String criterion,
        CallbackInfoReturnable<Boolean> cir, @Share("enderio$wasDone") LocalBooleanRef wasDone) {
        if (cir.getReturnValueZ() && !wasDone.get()
            && ((PlayerAdvancements) (Object) this).getOrStartProgress(holder).isDone()
            && holder.value().display().isPresent()) {
            UseGliderAdvancementBenefit.onEarnAdvancement(player, holder);
        }
    }
}
