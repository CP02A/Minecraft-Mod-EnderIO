package com.enderio.core.platform.neoforge.mixin.client;

import com.enderio.core.client.gui.screen.EnderContainerScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws {@link EnderContainerScreen#extractSlotOverlay} at the end of NeoForge's
 * {@code AbstractContainerScreen#renderSlotContents}, where {@code EnderContainerScreen} used to override it (so
 * subclass overrides calling {@code super} behave as before). The Fabric build has the same hook in
 * {@code extractSlot}.
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
    @Inject(method = "renderSlotContents", at = @At("TAIL"))
    private void endercore$extractSlotOverlay(GuiGraphicsExtractor graphics, ItemStack itemStack, Slot slot,
        @Nullable String itemCount, CallbackInfo ci) {
        if ((Object) this instanceof EnderContainerScreen<?> screen) {
            screen.extractSlotOverlay(graphics, slot);
        }
    }
}
