package com.enderio.core.platform.fabric;

import com.enderio.core.shim.neoforged.neoforge.registries.DeferredHolder;
import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Runs registrations that need a registered object (a block entity type, an item) as soon as it exists.
 * <p>
 * On NeoForge, platform registrations are queued and replayed in {@code RegisterCapabilitiesEvent}, after every
 * registry is filled. Fabric registers lookups directly, but shared code registers them during mod construction,
 * often before the {@code DeferredRegister} holding the object has been registered. Shim {@link DeferredHolder}s know
 * their key, so the task waits for that registry entry ({@link RegistryEntryAddedCallback}); any other supplier must
 * already resolve.
 */
public final class FabricRegistration {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ResourceKey<?>, List<Runnable>> PENDING = new HashMap<>();
    private static final Set<Identifier> LISTENING = new HashSet<>();

    private FabricRegistration() {
    }

    /**
     * Runs {@code task} once every supplier in {@code objects} resolves (immediately if they all do already).
     */
    public static synchronized void whenRegistered(List<? extends Supplier<?>> objects, Runnable task) {
        List<DeferredHolder<?, ?>> missing = new ArrayList<>();
        for (Supplier<?> object : objects) {
            if (object instanceof DeferredHolder<?, ?> holder && !holder.isBound()) {
                missing.add(holder);
            }
        }

        if (missing.isEmpty()) {
            task.run();
            return;
        }

        AtomicInteger remaining = new AtomicInteger(missing.size());
        for (DeferredHolder<?, ?> holder : missing) {
            listen(holder.key().registry());
            PENDING.computeIfAbsent(holder.key(), key -> new ArrayList<>()).add(() -> {
                if (remaining.decrementAndGet() == 0) {
                    task.run();
                }
            });
        }
    }

    public static void whenRegistered(Supplier<?> object, Runnable task) {
        whenRegistered(List.of(object), task);
    }

    /**
     * Logs registrations still waiting for an object that was never registered (e.g. a {@code DeferredRegister}
     * whose {@code register()} was not called); on NeoForge those would have failed as well.
     */
    static synchronized void reportPending() {
        if (!PENDING.isEmpty()) {
            LOGGER.error("{} Ender IO registrations are waiting for objects that were never registered: {}",
                PENDING.values().stream().mapToInt(List::size).sum(), PENDING.keySet());
        }
    }

    private static void listen(Identifier registryId) {
        if (!LISTENING.add(registryId)) {
            return;
        }

        Registry<?> registry = BuiltInRegistries.REGISTRY.getValue(registryId);
        if (registry == null) {
            throw new IllegalStateException("Unknown registry " + registryId);
        }

        listen(registry);
    }

    private static <T> void listen(Registry<T> registry) {
        RegistryEntryAddedCallback.event(registry).register((rawId, id, object) -> {
            List<Runnable> tasks;
            synchronized (FabricRegistration.class) {
                tasks = PENDING.remove(ResourceKey.create(registry.key(), id));
            }

            if (tasks != null) {
                tasks.forEach(Runnable::run);
            }
        });
    }
}
