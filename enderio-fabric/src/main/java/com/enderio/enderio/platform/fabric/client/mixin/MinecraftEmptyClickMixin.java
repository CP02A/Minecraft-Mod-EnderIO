package com.enderio.enderio.platform.fabric.client.mixin;

import com.enderio.enderio.client.content.travel.TravelClientEventHandler;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Right click with an empty hand on nothing (NeoForge: {@code PlayerInteractEvent.RightClickEmpty}, fired at the
 * same point of {@code startUseItem}: per hand, right before vanilla's {@code heldItem.isEmpty()} check for using the
 * item). Calls {@link TravelClientEventHandler#emptyClick}. Client only.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftEmptyClickMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Inject(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z",
        ordinal = 1))
    private void enderio$rightClickEmpty(CallbackInfo ci, @Local InteractionHand hand, @Local ItemStack heldItem) {
        LocalPlayer localPlayer = this.player;
        if (localPlayer != null && heldItem.isEmpty()
            && (this.hitResult == null || this.hitResult.getType() == HitResult.Type.MISS)) {
            TravelClientEventHandler.emptyClick(localPlayer, localPlayer.level(), hand, heldItem);
        }
    }
}
