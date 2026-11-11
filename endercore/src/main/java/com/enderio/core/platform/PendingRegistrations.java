package com.enderio.core.platform;

import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Collects registrations made during mod construction until the loader's registration callback runs.
 * <p>
 * Loader implementations use one per registration event. Adding after the event has run throws, so a registration
 * that came too late fails loudly instead of being silently lost. Events that fire more than once (e.g. on resource
 * reload) replay every entry each time.
 */
@ApiStatus.Internal
public final class PendingRegistrations<T> {
    private final String name;
    private final List<T> entries = new ArrayList<>();
    private boolean closed;

    /**
     * @param name what is registered, for error messages (e.g. "block entity capabilities").
     */
    public PendingRegistrations(String name) {
        this.name = name;
    }

    /**
     * @throws IllegalStateException if the registration event has already run.
     */
    public synchronized void add(T entry) {
        if (closed) {
            throw new IllegalStateException("Too late to register " + name
                + ": the loader has already processed them. Register during mod construction.");
        }

        entries.add(entry);
    }

    /**
     * Passes every entry to {@code registrar} and closes the list for further additions.
     */
    public synchronized void replay(Consumer<? super T> registrar) {
        closed = true;
        entries.forEach(registrar);
    }

    public synchronized boolean isClosed() {
        return closed;
    }

    public synchronized int size() {
        return entries.size();
    }
}
