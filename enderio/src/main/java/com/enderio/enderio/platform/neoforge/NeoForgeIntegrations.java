package com.enderio.enderio.platform.neoforge;

import com.enderio.enderio.api.integration.Integration;
import com.enderio.enderio.api.integration.IntegrationWrapper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

import java.util.function.Supplier;

/**
 * NeoForge registration for the deprecated integration API: as {@code IntegrationManager.wrapper}, and lets a
 * {@link NeoForgeIntegration} add its event listeners (what {@code IntegrationWrapper} did before the Fabric port).
 */
@Deprecated(forRemoval = true, since = "8.0.5")
@SuppressWarnings("removal")
public final class NeoForgeIntegrations {
    private NeoForgeIntegrations() {
    }

    public static <T extends Integration> IntegrationWrapper<T> wrapper(String modid, Supplier<Supplier<T>> integration,
        IEventBus modEventBus) {
        var wrapper = new IntegrationWrapper<>(modid, integration);
        wrapper.ifPresent(present -> {
            if (present instanceof NeoForgeIntegration neoForgeIntegration) {
                neoForgeIntegration.addEventListener(modEventBus, NeoForge.EVENT_BUS);
            }
        });
        return wrapper;
    }
}
