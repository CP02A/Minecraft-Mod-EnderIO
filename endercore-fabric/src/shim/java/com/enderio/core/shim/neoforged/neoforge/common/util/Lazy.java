package com.enderio.core.shim.neoforged.neoforge.common.util;

import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Fabric shim of NeoForge's {@code Lazy}: a thread-safe memoizing supplier that can be reset.
 */
public final class Lazy<T> implements Supplier<T> {
    private final Supplier<T> supplier;
    private boolean resolved;
    @Nullable
    private T value;

    private Lazy(Supplier<T> supplier) {
        this.supplier = Objects.requireNonNull(supplier);
    }

    public static <T> Lazy<T> of(Supplier<T> supplier) {
        return new Lazy<>(supplier);
    }

    public synchronized void invalidate() {
        resolved = false;
        value = null;
    }

    @Override
    public synchronized T get() {
        if (!resolved) {
            value = supplier.get();
            resolved = true;
        }

        return value;
    }
}
