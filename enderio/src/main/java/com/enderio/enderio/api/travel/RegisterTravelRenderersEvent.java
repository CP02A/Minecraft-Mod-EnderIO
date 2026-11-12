package com.enderio.enderio.api.travel;

import com.enderio.enderio.api.event.ApiEventListeners;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers renderers for travel target types (client only). Add a listener to {@link #LISTENERS} during mod
 * construction, on the physical client; Ender IO posts the event during client setup.
 */
public class RegisterTravelRenderersEvent {
    public static final ApiEventListeners<RegisterTravelRenderersEvent> LISTENERS = new ApiEventListeners<>();

    public interface TravelRendererFactory<T extends TravelTarget> {
        TravelRenderer<T> createRenderer();
    }

    private final Map<TravelTargetType<?>, TravelRendererFactory<?>> renderers = new ConcurrentHashMap<>();

    public <T extends TravelTarget> void register(TravelTargetType<T> type, TravelRendererFactory<T> rendererFactory) {
        renderers.put(type, rendererFactory);
    }

    public Map<TravelTargetType<?>, TravelRendererFactory<?>> getRenderers() {
        return Map.copyOf(renderers);
    }
}
