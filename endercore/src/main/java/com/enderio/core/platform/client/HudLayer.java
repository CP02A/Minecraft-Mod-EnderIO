package com.enderio.core.platform.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A layer of the in-game HUD, registered with {@link PlatformClient#registerHudLayer}. Same signature as NeoForge's
 * {@code GuiLayer} and Fabric's {@code HudElement}.
 */
@FunctionalInterface
public interface HudLayer {
    void render(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker);

    /**
     * Vanilla HUD layers a layer can be placed relative to (NeoForge {@code VanillaGuiLayers}, Fabric
     * {@code VanillaHudElements}).
     */
    enum Vanilla {
        CROSSHAIR
    }
}
