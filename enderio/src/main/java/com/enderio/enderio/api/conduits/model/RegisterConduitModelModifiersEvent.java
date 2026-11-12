package com.enderio.enderio.api.conduits.model;

import com.enderio.enderio.api.conduits.ConduitType;
import com.enderio.enderio.api.event.ApiEventListeners;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers conduit model modifiers (client only). Add a listener to {@link #LISTENERS} during mod construction, on
 * the physical client; Ender IO posts the event whenever models are loaded.
 */
public class RegisterConduitModelModifiersEvent {
    public static final ApiEventListeners<RegisterConduitModelModifiersEvent> LISTENERS = new ApiEventListeners<>();

    public interface ConduitCoreModelModifierFactory {
        ConduitModelModifier createModifier();
    }

    private final Map<ConduitType<?, ?>, ConduitCoreModelModifierFactory> modifiers = new ConcurrentHashMap<>();

    public void register(ConduitType<?, ?> type, ConduitCoreModelModifierFactory modifierFactory) {
        modifiers.put(type, modifierFactory);
    }

    public Map<ConduitType<?, ?>, ConduitCoreModelModifierFactory> getModifiers() {
        return Map.copyOf(modifiers);
    }
}
