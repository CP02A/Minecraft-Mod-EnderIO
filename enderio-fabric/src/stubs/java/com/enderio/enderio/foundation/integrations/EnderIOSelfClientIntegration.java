package com.enderio.enderio.foundation.integrations;

import com.enderio.enderio.api.integration.ClientIntegration;

/**
 * enderio-fabric stand-in (the shared class renders glider models with client classes that are excluded until the
 * Fabric client phase). No glider rendering on Fabric yet.
 */
public final class EnderIOSelfClientIntegration {
    public static final ClientIntegration INSTANCE = ClientIntegration.NOOP;

    private EnderIOSelfClientIntegration() {
    }
}
