package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.client.gui.screen.EnderContainerScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@link EnderContainerScreen#extractSlotOverlay} right after the slot contents (the item decorations) in
 * {@code extractSlot}, where NeoForge's {@code renderSlotContents} ends (endercore's NeoForge mixin hooks that).
 * Client only.
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
    @Inject(method = "extractSlot", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
    private void endercore$extractSlotOverlay(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY,
        CallbackInfo ci) {
        if ((Object) this instanceof EnderContainerScreen<?> screen) {
            screen.extractSlotOverlay(graphics, slot);
        }
    }
}
