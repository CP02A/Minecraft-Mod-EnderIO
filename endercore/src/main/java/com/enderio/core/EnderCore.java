package com.enderio.core;

import com.enderio.core.common.network.CoreNetwork;
import net.minecraft.resources.Identifier;

/**
 * Shared endercore constants and the loader-independent part of mod construction.
 * <p>
 * The loader entry points ({@code com.enderio.core.platform.neoforge.NeoForgeEnderCore} on NeoForge) call
 * {@link #init()} once while the mod is constructed.
 */
public final class EnderCore {
    // Stored here just to make sure its the same.
    // This definition is used *everywhere* else.
    public static final String MOD_ID = "endercore";

    private static boolean initialized;

    private EnderCore() {
    }

    public static Identifier loc(String name) {
        return Identifier.fromNamespaceAndPath(MOD_ID, name);
    }

    /**
     * Registers endercore's own content with the platform services. Call once, during mod construction.
     */
    public static synchronized void init() {
        if (initialized) {
            return;
        }

        initialized = true;
        CoreNetwork.register();
    }
}
