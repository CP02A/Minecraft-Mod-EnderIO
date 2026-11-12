package com.enderio.enderio.api.conduits.screen;

import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitType;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfig;
import com.enderio.enderio.api.event.ApiEventListeners;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers the screen types of conduit types (client only). Add a listener to {@link #LISTENERS} during mod
 * construction, on the physical client; Ender IO posts the event during client setup.
 */
public class RegisterConduitScreenTypesEvent {
    public static final ApiEventListeners<RegisterConduitScreenTypesEvent> LISTENERS = new ApiEventListeners<>();

    private final Map<ConduitType<?, ?>, ConduitScreenType<?>> screenTypes = new ConcurrentHashMap<>();

    public <T extends ConnectionConfig> void register(ConduitType<? extends Conduit<?, T>, ?> conduitType,
            ConduitScreenType<T> screenType) {
        screenTypes.put(conduitType, screenType);
    }

    public Map<ConduitType<?, ?>, ConduitScreenType<?>> getScreenTypes() {
        return Map.copyOf(screenTypes);
    }
}
