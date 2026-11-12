package com.enderio.enderio.screenshottests.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.common.Internal;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Fabric copy of the shared test-only JEI plugin (same class name, so the shared {@link JeiDriver} uses it): hands the
 * JEI runtime to the {@code jei} scenario and switches JEI's ingredient list overlay off. Registered through JEI's
 * {@code jei_mod_plugin} entrypoint (Fabric has no {@code @JeiPlugin} scan); the client game test mod is only loaded
 * by the screenshot run, so the overlay is always switched off.
 */
public final class ScreenshotJeiPlugin implements IModPlugin {

    private static volatile @Nullable IJeiRuntime runtime;

    public static @Nullable IJeiRuntime runtime() {
        return runtime;
    }

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("enderio_fabric_client_gametest", "jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        // No public API for this; the overlay toggle is what Ctrl+O flips.
        Internal.getClientToggleState().setOverlayEnabled(false);
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }
}
