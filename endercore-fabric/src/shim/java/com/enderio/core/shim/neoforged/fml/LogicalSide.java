package com.enderio.core.shim.neoforged.fml;

/**
 * Fabric shim of FML's {@code LogicalSide}.
 */
public enum LogicalSide {
    CLIENT,
    SERVER;

    public boolean isServer() {
        return !isClient();
    }

    public boolean isClient() {
        return this == CLIENT;
    }
}
