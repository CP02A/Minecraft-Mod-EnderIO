package com.enderio.enderio.platform.neoforge;

import com.enderio.enderio.api.integration.Integration;
import net.neoforged.bus.api.IEventBus;

/**
 * The NeoForge part of the deprecated integration API: integrations that listen to NeoForge events. Register them
 * with {@link NeoForgeIntegrations#wrapper}.
 */
@Deprecated(forRemoval = true, since = "8.0.5")
@SuppressWarnings("removal")
public interface NeoForgeIntegration extends Integration {
    default void addEventListener(IEventBus modEventBus, IEventBus forgeEventBus) {
    }
}
