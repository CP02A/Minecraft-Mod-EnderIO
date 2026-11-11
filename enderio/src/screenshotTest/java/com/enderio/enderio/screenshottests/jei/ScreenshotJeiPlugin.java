package com.enderio.enderio.screenshottests.jei;

import com.enderio.enderio.screenshottests.neoforge.EnderIOScreenshotTests;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.common.Internal;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Test-only JEI plugin: hands the JEI runtime to the {@code jei} scenario and switches JEI's ingredient list and
 * bookmark overlays off, so screens in every other scenario look the same with and without JEI.
 * <p>
 * JEI starts its runtime after the client joined a world and received the recipes, so {@link #runtime()} is null until
 * then.
 */
@JeiPlugin
public final class ScreenshotJeiPlugin implements IModPlugin {

    private static volatile @Nullable IJeiRuntime runtime;

    public static @Nullable IJeiRuntime runtime() {
        return runtime;
    }

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(EnderIOScreenshotTests.MOD_ID, "jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        if (Boolean.getBoolean("enderio.screenshots.run")) {
            // No public API for this; the overlay toggle is what Ctrl+O flips.
            Internal.getClientToggleState().setOverlayEnabled(false);
        }

        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }
}
