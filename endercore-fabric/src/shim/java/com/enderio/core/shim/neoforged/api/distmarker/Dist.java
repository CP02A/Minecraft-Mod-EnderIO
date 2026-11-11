package com.enderio.core.shim.neoforged.api.distmarker;

/**
 * Fabric shim of NeoForge's {@code Dist}: the physical side.
 */
public enum Dist {
    CLIENT,
    DEDICATED_SERVER;

    public boolean isDedicatedServer() {
        return !isClient();
    }

    public boolean isClient() {
        return this == CLIENT;
    }
}
