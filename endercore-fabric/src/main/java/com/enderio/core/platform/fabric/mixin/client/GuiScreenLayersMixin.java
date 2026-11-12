package com.enderio.core.platform.fabric.mixin.client;

import com.enderio.core.platform.fabric.client.ScreenLayers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Objects;

/**
 * NeoForge's screen layers on Fabric, see {@link ScreenLayers}. Client only.
 */
@Mixin(Gui.class)
abstract class GuiScreenLayersMixin implements ScreenLayers {
    @Shadow
    @Nullable
    private Screen screen;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    public abstract void setScreen(@Nullable Screen screen);

    /** The screens below the current one, top first. */
    @Unique
    private final Deque<Screen> endercore$screenLayers = new ArrayDeque<>();

    @Override
    public void endercore$pushScreenLayer(Screen screen) {
        if (this.screen != null) {
            endercore$screenLayers.push(this.screen);
        }
        this.screen = Objects.requireNonNull(screen);
        screen.init(minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight());
    }

    @Override
    public void endercore$popScreenLayer() {
        if (endercore$screenLayers.isEmpty()) {
            setScreen(null);
        } else {
            endercore$popScreenLayerInternal();
            if (this.screen != null) {
                this.screen.triggerImmediateNarration(false);
            }
        }
    }

    @Unique
    private void endercore$popScreenLayerInternal() {
        if (this.screen != null) {
            this.screen.removed();
        }
        this.screen = endercore$screenLayers.pop();
    }

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void endercore$clearScreenLayers(@Nullable Screen screen, CallbackInfo ci) {
        while (!endercore$screenLayers.isEmpty()) {
            endercore$popScreenLayerInternal();
        }
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderStateWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
    private void endercore$extractScreenLayers(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY,
        float partialTick, Operation<Void> original) {
        // Bottom layer first; the mouse is kept away so their widgets do not show as hovered (as NeoForge does).
        for (Iterator<Screen> layers = endercore$screenLayers.descendingIterator(); layers.hasNext(); ) {
            original.call(layers.next(), graphics, Integer.MAX_VALUE, Integer.MAX_VALUE, partialTick);
            graphics.nextStratum();
        }
        original.call(screen, graphics, mouseX, mouseY, partialTick);
    }
}
