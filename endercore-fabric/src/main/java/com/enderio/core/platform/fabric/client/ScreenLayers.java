package com.enderio.core.platform.fabric.client;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;

/**
 * NeoForge's screen layers ({@code Gui#pushScreenLayer}/{@code popScreenLayer}) on Fabric, added to {@link Gui} by
 * endercore's {@code GuiScreenLayersMixin} (prefixed members, isolation rule 4):
 * <ul>
 *     <li>push: the current screen moves to a layer stack without {@code removed()}; the new screen is set and
 *     initialised.</li>
 *     <li>pop: the top screen is {@code removed()} and the layer below becomes the screen again (no re-init); with
 *     no layer below, {@code setScreen(null)}.</li>
 *     <li>{@code setScreen} first pops every layer (as NeoForge's {@code clearScreenLayers}).</li>
 *     <li>Rendering: the layers below are drawn first, with the mouse far away and a new GUI stratum each.</li>
 * </ul>
 * Not done (unlike NeoForge): resizing the layers below when the window is resized.
 */
public interface ScreenLayers {
    void endercore$pushScreenLayer(Screen screen);

    void endercore$popScreenLayer();

    static ScreenLayers of(Gui gui) {
        return (ScreenLayers) gui;
    }
}
