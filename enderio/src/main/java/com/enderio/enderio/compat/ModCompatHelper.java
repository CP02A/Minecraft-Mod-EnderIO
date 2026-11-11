package com.enderio.enderio.compat;

import com.enderio.core.platform.Services;

public class ModCompatHelper {

    private static boolean initialized = false;
    private static boolean hasJEI;
    private static boolean hasIris;

    public static boolean hasRecipeViewer() {
        init();
        // Currently we only support JEI as a viewer.
        return hasJEI;
    }

    public static boolean hasIris() {
        init();
        return hasIris;
    }

    private static void init() {
        if (!initialized) {
            hasJEI = Services.PLATFORM.isModLoaded("jei");
            hasIris = Services.PLATFORM.isModLoaded("iris");
            initialized = true;
        }
    }
}
