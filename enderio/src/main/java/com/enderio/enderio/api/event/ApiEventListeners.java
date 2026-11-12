package com.enderio.enderio.api.event;

import org.jetbrains.annotations.ApiStatus;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Listeners for one of Ender IO's own API events (registration callbacks for addons), independent of the mod loader.
 * <p>
 * Replaces posting the event on the NeoForge mod bus: add a listener during mod construction; Ender IO posts the event
 * when it first needs the result. Listeners run in the order they were added, which is mod construction order
 * (dependencies first), as the mod bus dispatched them before.
 *
 * @param <E> the event type.
 */
@ApiStatus.AvailableSince("8.3.0")
@ApiStatus.Experimental
public final class ApiEventListeners<E> {
    private final List<Consumer<? super E>> listeners = new CopyOnWriteArrayList<>();

    public void addListener(Consumer<? super E> listener) {
        listeners.add(listener);
    }

    /**
     * Passes {@code event} to every listener.
     *
     * @return {@code event}.
     */
    @ApiStatus.Internal
    public E post(E event) {
        for (Consumer<? super E> listener : listeners) {
            listener.accept(event);
        }

        return event;
    }
}
